package cat.campusvida;

import cat.campusvida.application.TotpService;
import cat.campusvida.persistence.CampaignRepository;
import cat.campusvida.persistence.DonationPointRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.*;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
@Import(DonationIntegrationTest.ClockConfig.class)
class DonationIntegrationTest {
    private static final String PASSWORD = "CampusTest-2026!";
    private static final Instant START = Instant.parse("2027-01-20T09:00:00Z");

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        TestClock testClock() {
            return new TestClock(START);
        }
    }

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @LocalServerPort
    int port;

    @Autowired JdbcTemplate jdbc;
    @Autowired DonationPointRepository donationPoints;
    @Autowired CampaignRepository campaigns;
    @Autowired PasswordEncoder passwords;
    @Autowired JsonMapper json;
    @Autowired TestClock clock;
    @Autowired TotpService totp;

    @BeforeEach
    void reset() {
        clock.set(START);
        jdbc.update("DELETE FROM donations");
        jdbc.update("DELETE FROM student_profiles");
        jdbc.update("DELETE FROM users");
    }

    // ---- schema ----

    @Test
    void migrationAddsSecretsToEveryPoint() {
        assertEquals(5, jdbc.queryForObject("SELECT count(*) FROM donation_points", Integer.class));
        assertEquals(5, jdbc.queryForObject("SELECT count(*) FROM donation_points "
                + "WHERE secret = 'demo-secret-punt-' || id || '-not-for-production'", Integer.class));
    }

    @Test
    void validatedDonationNeedsATimestampButNoValidator() {
        UUID student = registerStudent(new Browser(port), "schema@example.cat");
        jdbc.update("INSERT INTO donations (donated_on, liters, points, validated, validated_at, validator_id, student_id, point_id) "
                + "VALUES (DATE '2026-10-14', 0.45, 10, TRUE, now(), NULL, ?, 1)", student);
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO donations (donated_on, liters, points, validated, validated_at, validator_id, student_id, point_id) "
                        + "VALUES (DATE '2026-10-15', 0.45, 10, TRUE, NULL, NULL, ?, 1)", student));
    }

    @Test
    void donationPointCatalogIsPublicAndNeverExposesSecrets() throws Exception {
        var response = new Browser(port).get("/api/punts");
        assertEquals(200, response.statusCode());
        JsonNode points = json.readTree(response.body());
        assertEquals(5, points.size());
        assertEquals(1, points.get(0).get("id").asInt());
        assertEquals("Hospital del Mar", points.get(0).get("nom").asText());
        assertEquals("Hospital", points.get(0).get("tipus").asText());
        assertFalse(points.get(0).get("adreca").asText().isBlank());
        assertEquals("De dilluns a divendres, 8:00-14:00", points.get(0).get("horari").asText());
        assertFalse(response.body().contains("secret"), "The TOTP secret must never leave the server");
        assertFalse(response.body().contains("demo-secret"));
        assertEquals(5, points.get(4).get("id").asInt());
    }

    @Test
    void entitiesMapAgainstTheSchema() {
        assertFalse(donationPoints.findById(5L).orElseThrow().getSecret().isBlank());
        var active = campaigns.findActiveOn(LocalDate.parse("2026-11-10"));
        assertEquals("Campanya de novembre", active.getFirst().getName());
    }

    // ---- registration of donations ----

    @Test
    void firstDonationIsValidatedImmediatelyWithBasePoints() throws Exception {
        Browser browser = new Browser(port);
        UUID student = registerStudent(browser, "first@example.cat");
        var response = browser.post("/api/donacions", donation(5, validCode(5)));
        assertEquals(201, response.statusCode(), response.body());
        JsonNode body = json.readTree(response.body());
        assertTrue(body.get("validada").asBoolean());
        assertEquals("2027-01-20", body.get("data").asText());
        assertEquals(0, new java.math.BigDecimal("0.45").compareTo(body.get("litres").decimalValue()));
        assertEquals(0, new java.math.BigDecimal("10").compareTo(body.get("puntsGenerats").decimalValue()));
        assertEquals(5, body.get("punt").get("id").asInt());
        assertTrue(body.get("campanya").isNull());
        assertFalse(response.body().contains("demo-secret"));
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM donations WHERE student_id = ? AND validated_at IS NOT NULL", Integer.class, student));
    }

    @Test
    void activeCampaignMultipliesFirstDonationOfTheYear() throws Exception {
        jdbc.update("INSERT INTO campaigns (id, name, starts_on, ends_on, multiplier, active, description) "
                + "OVERRIDING SYSTEM VALUE VALUES (900, 'Prova', DATE '2027-01-01', DATE '2027-01-31', 2.0, TRUE, '')");
        try {
            Browser browser = new Browser(port);
            registerStudent(browser, "campaign@example.cat");
            var response = browser.post("/api/donacions", donation(5, validCode(5)));
            assertEquals(201, response.statusCode(), response.body());
            JsonNode body = json.readTree(response.body());
            assertEquals(0, new java.math.BigDecimal("20").compareTo(body.get("puntsGenerats").decimalValue()));
            assertEquals(0, new java.math.BigDecimal("2").compareTo(body.get("campanya").get("multiplicador").decimalValue()));
        } finally {
            jdbc.update("DELETE FROM donations");
            jdbc.update("DELETE FROM campaigns WHERE id = 900");
        }
    }

    @Test
    void secondDonationOfTheSameYearGivesZeroPoints() throws Exception {
        Browser browser = new Browser(port);
        UUID student = registerStudent(browser, "second@example.cat");
        insertDonation(student, "2026-10-14");
        var response = browser.post("/api/donacions", donation(5, validCode(5)));
        assertEquals(201, response.statusCode(), response.body());
        assertEquals(0, java.math.BigDecimal.ZERO.compareTo(json.readTree(response.body()).get("puntsGenerats").decimalValue()));
    }

    @Test
    void firstDonationAfterSeptemberFirstStillScoresWhenPreviousWasInAugust() throws Exception {
        Browser browser = new Browser(port);
        UUID student = registerStudent(browser, "august@example.cat");
        insertDonation(student, "2026-08-01");
        var response = browser.post("/api/donacions", donation(5, validCode(5)));
        assertEquals(201, response.statusCode(), response.body());
        assertEquals(0, new java.math.BigDecimal("10").compareTo(json.readTree(response.body()).get("puntsGenerats").decimalValue()));
    }

    @Test
    void codeFromAnotherPointIsRejected() throws Exception {
        Browser browser = new Browser(port);
        UUID student = registerStudent(browser, "foreign@example.cat");
        var response = browser.post("/api/donacions", donation(2, validCode(1)));
        assertEquals(422, response.statusCode(), response.body());
        assertEquals("codi-incorrecte", json.readTree(response.body()).get("codi").asText());
        assertEquals(0, donationCount(student));
    }

    @Test
    void previousWindowCodeIsAcceptedButOlderIsNot() throws Exception {
        Browser accepted = new Browser(port);
        registerStudent(accepted, "window-a@example.cat");
        String codeA = validCode(5);
        clock.advance(Duration.ofSeconds(300));
        assertEquals(201, accepted.post("/api/donacions", donation(5, codeA)).statusCode());

        Browser rejected = new Browser(port);
        registerStudent(rejected, "window-b@example.cat");
        String codeB = validCode(5);
        clock.advance(Duration.ofSeconds(600));
        var response = rejected.post("/api/donacions", donation(5, codeB));
        assertEquals(422, response.statusCode(), response.body());
    }

    @Test
    void invalidBodiesAreRejected() throws Exception {
        Browser browser = new Browser(port);
        registerStudent(browser, "bodies@example.cat");
        for (String code : new String[]{"12345", "abcdef", null}) {
            var response = browser.post("/api/donacions", donation(5, code));
            assertEquals(422, response.statusCode(), response.body());
            assertEquals("codi", json.readTree(response.body()).get("camp").asText());
        }
        var noPoint = browser.post("/api/donacions", donation(null, "123456"));
        assertEquals(422, noPoint.statusCode());
        assertEquals("punt", json.readTree(noPoint.body()).get("camp").asText());
        var unknownField = browser.postRaw("/api/donacions", "{\"puntId\":5,\"codi\":\"123456\",\"data\":\"2020-01-01\"}", browser.csrf());
        assertEquals(400, unknownField.statusCode());
        var unknownPoint = browser.post("/api/donacions", donation(999, "123456"));
        assertEquals(422, unknownPoint.statusCode());
        assertEquals("punt", json.readTree(unknownPoint.body()).get("camp").asText());
    }

    @Test
    void onlyAuthenticatedStudentsWithCsrfCanDonate() throws Exception {
        Browser anonymous = new Browser(port);
        assertEquals(401, anonymous.post("/api/donacions", donation(5, validCode(5))).statusCode());

        Browser student = new Browser(port);
        registerStudent(student, "csrf@example.cat");
        assertEquals(403, student.postRaw("/api/donacions", json.writeValueAsString(donation(5, validCode(5))), null).statusCode());

        jdbc.update("INSERT INTO users (id, email, password_hash, role, enabled, created_at) VALUES (?, 'admin@example.cat', ?, 'ADMIN', TRUE, now())",
                UUID.randomUUID(), passwords.encode(PASSWORD));
        Browser admin = new Browser(port);
        var login = admin.post("/api/auth/login", Map.of("email", "admin@example.cat", "contrasenya", PASSWORD));
        assertEquals(200, login.statusCode(), login.body());
        assertEquals(403, admin.post("/api/donacions", donation(5, validCode(5))).statusCode());
    }

    // ---- interval, brute force, double submit ----

    @Test
    void donationTooSoonIsRejectedWithTheNextAllowedDate() throws Exception {
        Browser browser = new Browser(port);
        UUID student = registerStudent(browser, "soon@example.cat");
        insertDonation(student, "2026-11-21");
        var response = browser.post("/api/donacions", donation(5, validCode(5)));
        assertEquals(409, response.statusCode(), response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("interval", body.get("codi").asText());
        assertTrue(body.get("error").asText().contains("21/01/2027"), response.body());
    }

    @Test
    void donationExactlyTwoMonthsAfterIsAllowed() throws Exception {
        Browser browser = new Browser(port);
        UUID student = registerStudent(browser, "exact@example.cat");
        insertDonation(student, "2026-11-20");
        assertEquals(201, browser.post("/api/donacions", donation(5, validCode(5))).statusCode());
    }

    @Test
    void fiveWrongCodesBlockEvenTheCorrectOne() throws Exception {
        Browser browser = new Browser(port);
        registerStudent(browser, "brute@example.cat");
        String correct = validCode(5);
        assertNotEquals("000000", correct);
        for (int i = 0; i < 5; i++) {
            assertEquals(422, browser.post("/api/donacions", donation(5, "000000")).statusCode());
        }
        var blocked = browser.post("/api/donacions", donation(5, correct));
        assertEquals(429, blocked.statusCode(), blocked.body());
        assertEquals("massa-intents", json.readTree(blocked.body()).get("codi").asText());
        clock.advance(Duration.ofMinutes(10));
        assertEquals(201, browser.post("/api/donacions", donation(5, validCode(5))).statusCode());
    }

    @Test
    void simultaneousSubmissionsCreateExactlyOneDonation() throws Exception {
        Browser browser = new Browser(port);
        registerStudent(browser, "double@example.cat");
        String code = validCode(5);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Callable<Integer> submit = () -> {
                var csrf = browser.csrf();
                assertTrue(start.await(10, TimeUnit.SECONDS));
                return browser.post("/api/donacions", donation(5, code), csrf).statusCode();
            };
            Future<Integer> first = executor.submit(submit);
            Future<Integer> second = executor.submit(submit);
            start.countDown();
            var results = new ArrayList<>(List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS)));
            results.sort(Integer::compareTo);
            assertEquals(List.of(201, 409), results);
            assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM donations", Integer.class));
        }
    }

    // ---- staff withdraw donations ----

    @Test
    void withdrawnDonationDisappearsAndTheStudentCanDonateAndScoreAgain() throws Exception {
        Browser student = new Browser(port);
        UUID id = registerStudent(student, "withdraw@example.cat");
        var first = student.post("/api/donacions", donation(5, validCode(5)));
        assertEquals(201, first.statusCode(), first.body());
        long donationId = json.readTree(first.body()).get("id").asLong();
        assertEquals(409, student.post("/api/donacions", donation(5, validCode(5))).statusCode(), "2-month rule");

        Browser admin = loginAdmin();
        assertEquals(204, admin.delete("/api/donacions/" + donationId).statusCode());
        assertEquals(0, donationCount(id));
        assertEquals(0, json.readTree(student.get("/api/me").body()).get("donacions").size(), "Gone from the profile");
        JsonNode ranking = json.readTree(new Browser(port).get("/api/classificacio").body());
        for (JsonNode row : ranking.get("files")) {
            if (row.get("id").asInt() == 4) assertEquals(0, row.get("donacions").asInt(), "Gone from the ranking");
        }

        var again = student.post("/api/donacions", donation(5, validCode(5)));
        assertEquals(201, again.statusCode(), again.body());
        assertEquals(0, new java.math.BigDecimal("10").compareTo(json.readTree(again.body()).get("puntsGenerats").decimalValue()),
                "It is the first donation of the course again");
        assertEquals(404, admin.delete("/api/donacions/" + donationId).statusCode());
    }

    @Test
    void withdrawingTheScoringDonationPassesThePointsToTheNextOfTheCourse() throws Exception {
        UUID student = registerStudent(new Browser(port), "promote@example.cat");
        long scoring = insertDonation(student, "2026-09-20", 10);
        long second = insertDonation(student, "2026-12-01", 0);
        long nextCourse = insertDonation(student, "2027-09-15", 10);

        assertEquals(204, loginAdmin().delete("/api/donacions/" + scoring).statusCode());
        assertEquals(0, new java.math.BigDecimal("10").compareTo(
                jdbc.queryForObject("SELECT points FROM donations WHERE id = ?", java.math.BigDecimal.class, second)));
        assertEquals(0, new java.math.BigDecimal("10").compareTo(
                jdbc.queryForObject("SELECT points FROM donations WHERE id = ?", java.math.BigDecimal.class, nextCourse)));
    }

    @Test
    void onlyStaffCanWithdrawDonations() throws Exception {
        Browser student = new Browser(port);
        UUID id = registerStudent(student, "nostaff@example.cat");
        long donationId = insertDonation(id, "2026-10-01", 10);
        assertEquals(403, student.delete("/api/donacions/" + donationId).statusCode());
        assertEquals(401, new Browser(port).delete("/api/donacions/" + donationId).statusCode());
        assertEquals(1, donationCount(id));
    }

    // ---- helpers ----

    private Browser loginAdmin() throws Exception {
        jdbc.update("INSERT INTO users (id, email, password_hash, role, enabled, created_at) VALUES (?, 'staff@example.cat', ?, 'ADMIN', TRUE, now())",
                UUID.randomUUID(), passwords.encode(PASSWORD));
        Browser admin = new Browser(port);
        var login = admin.post("/api/auth/login", Map.of("email", "staff@example.cat", "contrasenya", PASSWORD));
        assertEquals(200, login.statusCode(), login.body());
        return admin;
    }

    private long insertDonation(UUID student, String date, int points) {
        return jdbc.queryForObject("INSERT INTO donations (donated_on, liters, points, validated, validated_at, student_id, point_id) "
                + "VALUES (?::date, 0.45, ?, TRUE, now(), ?, 1) RETURNING id", Long.class, date, points, student);
    }

    private String validCode(long pointId) {
        String secret = jdbc.queryForObject("SELECT secret FROM donation_points WHERE id = ?", String.class, pointId);
        return totp.currentCode(secret);
    }

    private int donationCount(UUID student) {
        return jdbc.queryForObject("SELECT count(*) FROM donations WHERE student_id = ?", Integer.class, student);
    }

    private void insertDonation(UUID student, String date) {
        jdbc.update("INSERT INTO donations (donated_on, liters, points, validated, validated_at, student_id, point_id) "
                + "VALUES (?::date, 0.45, 0, TRUE, now(), ?, 1)", date, student);
    }

    private UUID registerStudent(Browser browser, String email) {
        try {
            var payload = new LinkedHashMap<String, Object>();
            payload.put("nom", "Anna");
            payload.put("cognom", "Garcia");
            payload.put("email", email);
            payload.put("contrasenya", PASSWORD);
            payload.put("universitatId", 4);
            var response = browser.post("/api/auth/registre", payload);
            assertEquals(201, response.statusCode(), response.body());
            return UUID.fromString(json.readTree(response.body()).get("id").asText());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, Object> donation(Integer pointId, String code) {
        var payload = new LinkedHashMap<String, Object>();
        payload.put("puntId", pointId);
        payload.put("codi", code);
        return payload;
    }

    private record Csrf(String header, String token) { }

    private class Browser {
        private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        private final HttpClient client = HttpClient.newBuilder().cookieHandler(cookies)
                .connectTimeout(Duration.ofSeconds(10)).build();
        private final String base;

        Browser(int port) { base = "http://localhost:" + port; }

        HttpResponse<String> get(String path) throws Exception {
            return client.send(HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(20))
                    .GET().build(), HttpResponse.BodyHandlers.ofString());
        }

        Csrf csrf() throws Exception {
            var response = get("/api/auth/csrf");
            assertEquals(200, response.statusCode());
            var token = json.readTree(response.body());
            return new Csrf(token.get("headerName").asText(), token.get("token").asText());
        }

        HttpResponse<String> post(String path, Object payload) throws Exception { return post(path, payload, csrf()); }

        HttpResponse<String> post(String path, Object payload, Csrf token) throws Exception {
            return postRaw(path, payload == null ? "" : json.writeValueAsString(payload), token);
        }

        HttpResponse<String> postRaw(String path, String body, Csrf token) throws Exception {
            var request = HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(20))
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body));
            if (token != null) request.header(token.header(), token.token());
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }

        HttpResponse<String> delete(String path) throws Exception {
            Csrf token = csrf();
            return client.send(HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(20))
                    .header(token.header(), token.token()).DELETE().build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
