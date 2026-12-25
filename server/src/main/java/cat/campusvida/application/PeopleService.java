package cat.campusvida.application;

import cat.campusvida.application.exception.InvalidRequestException;
import cat.campusvida.application.exception.NotFoundException;
import cat.campusvida.application.outputDTO.PeoplePage;
import cat.campusvida.application.outputDTO.PersonDetail;
import cat.campusvida.persistence.StudentProfileRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Staff view of the registered donors: search, detail and a spreadsheet export. */
@Service
public class PeopleService {
    /** Folds the Catalan accented letters so «alvarez» finds «Àlvarez» and sorting ignores accents. */
    private static final String FOLD = "lower(translate(%s, 'ÀÁÈÉÍÏÒÓÚÜÇàáèéíïòóúüçÑñ', 'AAEEIIOOUUCaaeeiioouucNn'))";
    /** The only columns the list may be sorted by (never interpolate user input into SQL). */
    private static final Map<String, List<String>> SORTS = Map.of(
            "cognom", List.of(FOLD.formatted("p.last_name"), FOLD.formatted("p.first_name")),
            "email", List.of("u.email"),
            "universitatSigla", List.of("un.abbreviation"),
            "donacions", List.of("donations"),
            "ultimaDonacio", List.of("last_donation"),
            "dataRegistre", List.of("u.created_at"));
    private static final int MAX_PAGE_SIZE = 100;

    private final JdbcTemplate jdbc;
    private final StudentProfileRepository profiles;
    private final AccountService accounts;
    private final UniversityService universities;
    private final ProfileService profileService;
    private final Clock clock;

    public PeopleService(JdbcTemplate jdbc, StudentProfileRepository profiles, AccountService accounts,
                         UniversityService universities, ProfileService profileService, Clock clock) {
        this.jdbc = jdbc;
        this.profiles = profiles;
        this.accounts = accounts;
        this.universities = universities;
        this.profileService = profileService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PeoplePage list(String query, Long universityId, int page, int size, String sort, String direction) {
        List<String> order = SORTS.get(sort == null ? "cognom" : sort);
        if (order == null) throw new InvalidRequestException("No es pot ordenar per aquest camp.", "ordre");
        String dir = direction == null ? "asc" : direction.toLowerCase(Locale.ROOT);
        if (!dir.equals("asc") && !dir.equals("desc")) throw new InvalidRequestException("L'ordre ha de ser asc o desc.", "direccio");
        if (page < 1) throw new InvalidRequestException("La pàgina ha de ser 1 o més.", "pagina");
        if (size < 1 || size > MAX_PAGE_SIZE) throw new InvalidRequestException("La mida ha de ser entre 1 i 100.", "mida");

        var where = new StringBuilder(" WHERE TRUE");
        var params = new ArrayList<Object>();
        if (query != null && !query.isBlank()) {
            where.append(" AND ").append(FOLD.formatted("p.first_name || ' ' || p.last_name || ' ' || u.email"))
                    .append(" LIKE ? ESCAPE '\\'");
            params.add("%" + fold(query.strip()).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
        }
        if (universityId != null) {
            where.append(" AND p.university_id = ?");
            params.add(universityId);
        }
        String from = " FROM student_profiles p JOIN users u ON u.id = p.user_id JOIN universities un ON un.id = p.university_id";
        long total = jdbc.queryForObject("SELECT count(*)" + from + where, Long.class, params.toArray());

        String direction2 = dir.equals("asc") ? " ASC" : " DESC";
        String orderBy = String.join(", ", order.stream().map(c -> c + direction2 + " NULLS LAST").toList());
        var pageParams = new ArrayList<>(params);
        pageParams.add(size);
        pageParams.add((long) (page - 1) * size);
        List<PeoplePage.Person> items = jdbc.query("""
                SELECT u.id, p.first_name, p.last_name, u.email, p.university_id, u.created_at, un.abbreviation, un.name,
                       (SELECT count(*) FROM donations d WHERE d.student_id = p.user_id AND d.validated) AS donations,
                       (SELECT max(d.donated_on) FROM donations d WHERE d.student_id = p.user_id AND d.validated) AS last_donation
                """ + from + where + " ORDER BY " + orderBy + ", u.id LIMIT ? OFFSET ?",
                (rs, i) -> new PeoplePage.Person(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getLong(5), rs.getObject(6, OffsetDateTime.class).toInstant(), rs.getString(7), rs.getString(8),
                        rs.getLong(9), rs.getObject(10, LocalDate.class)),
                pageParams.toArray());
        return new PeoplePage(total, page, size, items);
    }

    @Transactional(readOnly = true)
    public PersonDetail detail(UUID studentId) {
        var profile = profiles.findById(studentId).orElseThrow(() -> new NotFoundException("Persona no trobada."));
        return new PersonDetail(accounts.current(studentId), universities.get(profile.getUniversity().getId()),
                profileService.history(studentId));
    }

    /** Excel-friendly: UTF-8 with BOM, «;» separators, CRLF, and cells that would start a formula neutralised. */
    @Transactional(readOnly = true)
    public String csv() {
        var lines = new ArrayList<String>();
        lines.add("Nom;Cognoms;Correu;Universitat;Data d'alta;Donacions validades");
        jdbc.query("""
                SELECT p.first_name, p.last_name, u.email, un.name, u.created_at,
                       (SELECT count(*) FROM donations d WHERE d.student_id = p.user_id AND d.validated)
                FROM student_profiles p JOIN users u ON u.id = p.user_id JOIN universities un ON un.id = p.university_id
                ORDER BY p.last_name, p.first_name, u.id
                """, rs -> {
            LocalDate registered = rs.getObject(5, OffsetDateTime.class).atZoneSameInstant(clock.getZone()).toLocalDate();
            lines.add(String.join(";", cell(rs.getString(1)), cell(rs.getString(2)), cell(rs.getString(3)),
                    cell(rs.getString(4)), cell(registered.toString()), cell(String.valueOf(rs.getLong(6)))));
        });
        return "\uFEFF" + String.join("\r\n", lines) + "\r\n";
    }

    private static String cell(String value) {
        String text = value == null ? "" : value;
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) text = "'" + text;
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    private static String fold(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
