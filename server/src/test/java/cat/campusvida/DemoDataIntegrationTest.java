package cat.campusvida;

import cat.campusvida.application.TotpService;
import cat.campusvida.bootstrap.DemoDataSeeder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.*;

/** The {@code demo} profile fills an empty database with data that obeys the real competition rules. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("demo")
@Testcontainers(disabledWithoutDocker = true)
class DemoDataIntegrationTest {
    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired DemoDataSeeder seeder;
    @Autowired PasswordEncoder passwords;
    @Autowired TotpService totp;
    @Autowired tools.jackson.databind.json.JsonMapper json;

    @Test
    void seedsPeopleDonationsAndTheDemoAccountsFollowingTheRules() throws Exception {
        assertTrue(jdbc.queryForObject("SELECT count(*) FROM student_profiles", Integer.class) > 150);
        assertTrue(jdbc.queryForObject("SELECT count(*) FROM donations", Integer.class) > 100);
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM users WHERE email = 'admin@campusvida.cat' AND role = 'ADMIN'", Integer.class));
        assertEquals(13L, jdbc.queryForObject("""
                SELECT p.university_id FROM users u JOIN student_profiles p ON p.user_id = u.id
                WHERE u.email = 'estudiant@campusvida.cat' AND u.role = 'STUDENT'
                """, Long.class));
        assertEquals(0, jdbc.queryForObject("""
                SELECT count(*) FROM donations d JOIN users u ON u.id = d.student_id WHERE u.email = 'estudiant@campusvida.cat'
                """, Integer.class), "The shared student starts without donations, so the first one scores");
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM users WHERE email IN ('anna@demo.cat', 'admin@bst.cat')", Integer.class));
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM users WHERE email NOT LIKE '%@demo.cat'", Integer.class),
                "Only the two shared accounts are real; the rest are fictitious");
        String fictitious = jdbc.queryForObject("SELECT password_hash FROM users WHERE email LIKE '%@demo.cat' LIMIT 1", String.class);
        assertFalse(passwords.matches("demo1234", fictitious), "Fictitious people cannot sign in");

        assertEquals(0, jdbc.queryForObject("""
                SELECT count(*) FROM (SELECT student_id FROM donations WHERE points > 0
                GROUP BY student_id, CASE WHEN extract(month FROM donated_on) >= 9 THEN extract(year FROM donated_on)
                                          ELSE extract(year FROM donated_on) - 1 END HAVING count(*) > 1) x
                """, Integer.class), "Only the first donation of a course scores");
        assertEquals(0, jdbc.queryForObject("""
                SELECT count(*) FROM donations a JOIN donations b ON a.student_id = b.student_id AND a.id < b.id
                WHERE b.donated_on < a.donated_on + interval '2 months' AND a.donated_on < b.donated_on + interval '2 months'
                """, Integer.class), "Two donations are always at least two months apart");
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM donations WHERE donated_on >= current_date", Integer.class));

        var client = HttpClient.newHttpClient();
        var demo = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/demo")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, demo.statusCode());
        assertFalse(demo.body().contains("2026") || demo.body().contains("campusvida.cat"), "The endpoint never sends the accounts");

        int people = jdbc.queryForObject("SELECT count(*) FROM users", Integer.class);
        seeder.run(null);
        assertEquals(people, jdbc.queryForObject("SELECT count(*) FROM users", Integer.class), "Never seeds twice");
    }

    @Test
    void demoShowsTheCodeOfAPointSoAnyDeviceCanDonate() throws Exception {
        var client = HttpClient.newHttpClient();
        var response = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/demo/codi/3")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response.body());
        var body = json.readTree(response.body());
        String secret = jdbc.queryForObject("SELECT secret FROM donation_points WHERE id = 3", String.class);
        assertTrue(totp.matches(secret, body.get("codi").asText()), "The code is the one the server accepts");
        int remaining = body.get("segonsRestants").asInt();
        assertTrue(remaining >= 1 && remaining <= TotpService.STEP_SECONDS);
        assertFalse(response.body().contains("secret"), "Never the secret, only the code");

        var unknown = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/demo/codi/999")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(404, unknown.statusCode());
    }
}
