package cat.campusvida.application;

import cat.campusvida.application.exception.InvalidRequestException;
import cat.campusvida.application.outputDTO.AdminStatistics;
import cat.campusvida.application.outputDTO.GeneralStatistics;
import cat.campusvida.application.outputDTO.RankingInformation;
import cat.campusvida.application.outputDTO.RankingRow;
import cat.campusvida.domain.DonationRules;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Collator;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Read model of the competition. Everything is derived from the donations table on every call, so the ranking
 * can never disagree with the data. Only the first validated donation of a student in a course carries points;
 * that rule is applied when a donation is stored, so here points are simply summed.
 */
@Service
public class RankingService {
    /** The score is expressed per this many students of the university. */
    private static final BigDecimal PER_STUDENTS = BigDecimal.valueOf(1000);

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public RankingService(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** @param course «2026-2027», or null for the default course (see {@link #defaultCourse()}). */
    @Transactional(readOnly = true)
    public RankingInformation ranking(String course) {
        String label = course == null ? defaultCourse() : requireCourse(course);
        return new RankingInformation(label, rows(label), clock.instant());
    }

    /** The current course if it already has donations (or nothing exists yet); otherwise the latest one with data. */
    @Transactional(readOnly = true)
    public String defaultCourse() {
        LocalDate today = LocalDate.now(clock);
        String current = DonationRules.academicYearLabel(today);
        LocalDate latest = jdbc.queryForObject("SELECT max(donated_on) FROM donations", LocalDate.class);
        if (latest == null) return current;
        Boolean currentHasData = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM donations WHERE donated_on BETWEEN ? AND ?)",
                Boolean.class, DonationRules.academicYearStart(today), DonationRules.academicYearEnd(today));
        return Boolean.TRUE.equals(currentHasData) ? current : DonationRules.academicYearLabel(latest);
    }

    @Transactional(readOnly = true)
    public GeneralStatistics general() {
        return jdbc.queryForObject("""
                SELECT (SELECT count(*) FROM student_profiles),
                       (SELECT count(*) FROM universities),
                       (SELECT count(*) FROM donations),
                       (SELECT count(*) FROM donations WHERE validated),
                       COALESCE((SELECT sum(liters) FROM donations WHERE validated), 0)
                """, (rs, i) -> new GeneralStatistics(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getLong(4),
                rs.getBigDecimal(5)));
    }

    @Transactional(readOnly = true)
    public AdminStatistics administration() {
        String course = defaultCourse();
        var noCampaign = jdbc.queryForObject("SELECT count(*) FROM donations WHERE validated AND campaign_id IS NULL", Long.class);
        var byCampaign = new java.util.ArrayList<AdminStatistics.CampaignCount>();
        byCampaign.add(new AdminStatistics.CampaignCount("Sense campanya", noCampaign));
        byCampaign.addAll(jdbc.query("""
                SELECT c.name, count(d.id) FROM campaigns c
                LEFT JOIN donations d ON d.campaign_id = c.id AND d.validated
                GROUP BY c.id, c.name ORDER BY c.id
                """, (rs, i) -> new AdminStatistics.CampaignCount(rs.getString(1), rs.getLong(2))));
        var byMonth = jdbc.query("""
                SELECT to_char(donated_on, 'YYYY-MM'), count(*) FROM donations WHERE validated
                GROUP BY 1 ORDER BY 1
                """, (rs, i) -> new AdminStatistics.MonthCount(rs.getString(1), rs.getLong(2)));
        return new AdminStatistics(course, general(), rows(course), byCampaign, byMonth);
    }

    /** Winner of each closed course, oldest first. */
    @Transactional(readOnly = true)
    public List<cat.campusvida.application.outputDTO.WinnerInformation> winners() {
        return jdbc.query("""
                SELECT y.label, w.university_id FROM edition_winners w
                JOIN academic_years y ON y.id = w.academic_year_id ORDER BY y.starts_on
                """, (rs, i) -> new cat.campusvida.application.outputDTO.WinnerInformation(rs.getString(1), rs.getLong(2)));
    }

    private static String requireCourse(String course) {
        if (DonationRules.academicYearStart(course).isEmpty()) {
            throw new InvalidRequestException("El curs ha de tenir el format 2026-2027.", "curs");
        }
        return course;
    }

    private List<RankingRow> rows(String course) {
        LocalDate from = DonationRules.academicYearStart(course).orElseThrow();
        LocalDate to = DonationRules.academicYearEnd(from);
        record Raw(Long id, String name, String abbreviation, String city, int students, long registered,
                   long donors, long donations, BigDecimal points, BigDecimal liters) { }
        List<Raw> raw = jdbc.query("""
                SELECT u.id, u.name, u.abbreviation, u.city, u.student_count,
                       count(DISTINCT p.user_id),
                       count(d.id) FILTER (WHERE d.points > 0),
                       count(d.id),
                       COALESCE(sum(d.points), 0),
                       COALESCE(sum(d.liters), 0)
                FROM universities u
                LEFT JOIN student_profiles p ON p.university_id = u.id
                LEFT JOIN donations d ON d.student_id = p.user_id AND d.validated AND d.donated_on BETWEEN ? AND ?
                GROUP BY u.id
                """, (rs, i) -> new Raw(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getInt(5),
                rs.getLong(6), rs.getLong(7), rs.getLong(8), rs.getBigDecimal(9), rs.getBigDecimal(10)), from, to);

        Collator catalan = Collator.getInstance(Locale.of("ca"));
        record Scored(Raw raw, BigDecimal score) { }
        List<Scored> scored = raw.stream()
                .map(r -> new Scored(r, r.students() == 0 ? BigDecimal.ZERO
                        : r.points().multiply(PER_STUDENTS).divide(BigDecimal.valueOf(r.students()), 2, RoundingMode.HALF_UP)))
                .sorted(Comparator.<Scored, BigDecimal>comparing(Scored::score).reversed()
                        .thenComparing(s -> s.raw().liters(), Comparator.reverseOrder())
                        .thenComparing(s -> s.raw().name(), catalan))
                .toList();
        var result = new java.util.ArrayList<RankingRow>(scored.size());
        for (int i = 0; i < scored.size(); i++) {
            Raw r = scored.get(i).raw();
            result.add(new RankingRow(r.id(), r.name(), r.abbreviation(), r.city(), r.students(), r.registered(),
                    r.donors(), r.donations(), r.points(), r.liters(), scored.get(i).score(), i + 1));
        }
        return List.copyOf(result);
    }
}
