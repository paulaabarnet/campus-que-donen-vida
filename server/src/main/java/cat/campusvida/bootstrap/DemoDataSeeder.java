package cat.campusvida.bootstrap;

import cat.campusvida.domain.DonationRules;
import cat.campusvida.persistence.CampaignRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Fills an EMPTY database with fictitious people and donations so the product can be shown. Only exists with the
 * {@code demo} profile (never enable it in production: it creates accounts with publicly known passwords).
 * The only accounts that can sign in are the two shared ones listed in CREDENCIALS.md (they also match the demo
 * buttons of the web). The fictitious people only fill the rankings: their password is random and never stored.
 */
@Component
@Profile("demo")
public class DemoDataSeeder implements ApplicationRunner {
    static final String STUDENT_EMAIL = "estudiant@campusvida.cat", STUDENT_PASSWORD = "estudiant2026";
    static final String ADMIN_EMAIL = "admin@campusvida.cat", ADMIN_PASSWORD = "admin2026";
    /** TecnoCampus: the university of the shared student account. */
    static final long STUDENT_UNIVERSITY = 13;
    /** Registered people per university id 1..13 (TecnoCampus, the last one, leads the proportional ranking). */
    private static final int[] REGISTERED = {22, 18, 16, 14, 12, 8, 11, 10, 9, 9, 6, 3, 30};
    private static final String[] NAMES = {"Marc", "Sara", "Joan", "Laura", "Pau", "Marta", "Àlex", "Núria", "Jordi", "Clara",
            "Arnau", "Júlia", "Biel", "Carla", "Oriol", "Mireia", "Pol", "Aina", "Roger", "Ona"};
    private static final String[] SURNAMES = {"Garcia", "Puig", "Vidal", "Ferrer", "Soler", "Mas", "Roca", "Serra", "Pons",
            "Camps", "Font", "Vila", "Costa", "Bosch", "Sala", "Prat"};
    private static final Logger LOG = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final CampaignRepository campaigns;
    private final Clock clock;

    public DemoDataSeeder(JdbcTemplate jdbc, PasswordEncoder passwords, CampaignRepository campaigns, Clock clock) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.campaigns = campaigns;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (jdbc.queryForObject("SELECT count(*) FROM users", Long.class) > 0) {
            if (jdbc.queryForObject("SELECT count(*) FROM users WHERE email = ?", Long.class, ADMIN_EMAIL) == 0) {
                LOG.warn("This database was filled by an older demo and lacks the shared accounts of CREDENCIALS.md. "
                        + "Run server\\demo.ps1 -Reinicia to recreate it.");
            } else {
                LOG.info("Demo data not loaded: the database already has accounts.");
            }
            return;
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate courseStart = DonationRules.academicYearStart(today);
        // Donations fall between a week into the course and yesterday (at least a few days of history).
        LocalDate first = courseStart.plusDays(7).isBefore(today.minusDays(3)) ? courseStart.plusDays(7) : today.minusDays(30);
        LocalDate last = today.minusDays(1);
        Random random = new Random(7);
        // Nobody knows this password, so the fictitious people cannot sign in.
        String fictitiousHash = passwords.encode(UUID.randomUUID().toString());

        jdbc.update("INSERT INTO users (id, email, password_hash, role, enabled, created_at) VALUES (?, ?, ?, 'ADMIN', TRUE, ?)",
                UUID.randomUUID(), ADMIN_EMAIL, passwords.encode(ADMIN_PASSWORD), at(first.minusDays(7)));

        // The shared student starts without donations: the first one scores, and staff can withdraw it to try again.
        student(STUDENT_EMAIL, passwords.encode(STUDENT_PASSWORD), "Nil", "Exemple", STUDENT_UNIVERSITY, first.minusDays(5));

        int counter = 1;
        for (int university = 1; university <= REGISTERED.length; university++) {
            for (int k = 0; k < REGISTERED[university - 1]; k++, counter++) {
                String name = NAMES[random.nextInt(NAMES.length)], surname = SURNAMES[random.nextInt(SURNAMES.length)];
                UUID id = student("estudiant" + counter + "@demo.cat", fictitiousHash, name, surname, university,
                        first.minusDays(1 + random.nextInt(7)));
                long span = Math.max(1, ChronoUnit.DAYS.between(first, last));
                int point = 1 + random.nextInt(5);
                if (counter % 9 == 0) continue;                       // registered but has not donated yet
                if (counter % 5 == 1 && span > 62) {                  // two donations: only the first scores
                    LocalDate early = first.plusDays(random.nextInt(5));
                    donation(id, early, point, true);
                    LocalDate second = early.plusMonths(2).plusDays(random.nextInt(5));
                    if (!second.isAfter(last)) donation(id, second, point, false);
                } else {
                    donation(id, first.plusDays(random.nextLong(span + 1)), point, true);
                }
            }
        }
        LOG.warn("Demo data loaded: {} fictitious people. Shared accounts {} and {} have PUBLIC passwords (CREDENCIALS.md) — never use the demo profile in production.",
                counter - 1, STUDENT_EMAIL, ADMIN_EMAIL);
    }

    private UUID student(String email, String hash, String name, String surname, long university, LocalDate registered) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users (id, email, password_hash, role, enabled, created_at) VALUES (?, ?, ?, 'STUDENT', TRUE, ?)",
                id, email, hash, at(registered));
        jdbc.update("INSERT INTO student_profiles (user_id, first_name, last_name, university_id) VALUES (?, ?, ?, ?)",
                id, name, surname, university);
        return id;
    }

    /** Applies the real rule: only the first donation of the course scores, ×multiplier of the campaign of that day. */
    private void donation(UUID student, LocalDate date, int point, boolean firstOfCourse) {
        var campaign = campaigns.findActiveOn(date).stream().findFirst().orElse(null);
        BigDecimal points = DonationRules.points(firstOfCourse, campaign == null ? null : campaign.getMultiplier());
        jdbc.update("INSERT INTO donations (donated_on, liters, points, validated, validated_at, student_id, point_id, campaign_id, created_at) "
                        + "VALUES (?, ?, ?, TRUE, ?, ?, ?, ?, ?)",
                date, DonationRules.LITERS, points, at(date), student, point, campaign == null ? null : campaign.getId(), at(date));
    }

    private OffsetDateTime at(LocalDate date) {
        return date.atTime(10, 30).atZone(clock.getZone()).toOffsetDateTime();
    }
}
