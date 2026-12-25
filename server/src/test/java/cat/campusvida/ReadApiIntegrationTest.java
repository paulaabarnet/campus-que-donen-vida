package cat.campusvida;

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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Read models (ranking, statistics, profile, forecast) and the administrator's campaign management. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
@Import(ReadApiIntegrationTest.ClockConfig.class)
class ReadApiIntegrationTest {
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

    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwords;
    @Autowired JsonMapper json;
    @Autowired TestClock clock;

    @BeforeEach
    void reset() {
        clock.set(START);
        jdbc.update("DELETE FROM donations");
        jdbc.update("DELETE FROM student_profiles");
        jdbc.update("DELETE FROM users");
        jdbc.update("DELETE FROM campaigns WHERE id > 4");
        jdbc.update("UPDATE campaigns SET active = TRUE");
    }

    // ---- public catalogue ----

    @Test
    void campaignsArePublicAndOrderedByStartDate() throws Exception {
        var response = new Browser().get("/api/campanyes");
        assertEquals(200, response.statusCode());
        JsonNode list = json.readTree(response.body());
        assertEquals(4, list.size());
        assertEquals("Campanya de tardor", list.get(0).get("nom").asText());
        assertEquals("2026-10-01", list.get(0).get("dataInici").asText());
        assertEquals("2026-10-31", list.get(0).get("dataFi").asText());
        assertEquals(0, new BigDecimal("1.5").compareTo(list.get(0).get("multiplicador").decimalValue()));
        assertTrue(list.get(0).get("activa").asBoolean());
        assertFalse(list.get(0).get("descripcio").asText().isBlank());
        assertEquals("Campanya de primavera", list.get(3).get("nom").asText());
    }

    @Test
    void rankingCountsOnlyTheCourseAndOrdersByProportionalScore() throws Exception {
        Browser anna = new Browser(), pau = new Browser(), old = new Browser();
        UUID a = register(anna, "anna@example.cat", 4);
        UUID p = register(pau, "pau@example.cat", 1);
        UUID o = register(old, "old@example.cat", 4);
        donation(a, "2026-10-14", 15, 1);
        donation(a, "2026-12-20", 0, null);
        donation(p, "2026-11-05", 20, 2);
        donation(o, "2025-12-01", 10, null); // previous course: must not count

        var response = new Browser().get("/api/classificacio");
        assertEquals(200, response.statusCode());
        JsonNode body = json.readTree(response.body());
        assertEquals("2026-2027", body.get("curs").asText());
        assertFalse(body.get("actualitzat").asText().isBlank());
        JsonNode rows = body.get("files");
        assertEquals(13, rows.size());

        BigDecimal upfScore = score(15, 4), uabScore = score(20, 1);
        JsonNode first = rows.get(0), second = rows.get(1);
        boolean uabFirst = uabScore.compareTo(upfScore) >= 0;
        assertEquals(uabFirst ? 1 : 4, first.get("id").asInt());
        assertEquals(uabFirst ? 4 : 1, second.get("id").asInt());
        assertEquals(1, first.get("posicio").asInt());
        assertEquals(2, second.get("posicio").asInt());

        JsonNode upf = row(rows, 4);
        assertEquals(0, upfScore.compareTo(upf.get("puntuacio").decimalValue()));
        assertEquals(0, new BigDecimal("15").compareTo(upf.get("puntsTotals").decimalValue()));
        assertEquals(2, upf.get("registrats").asInt());          // Anna and the one from the previous course
        assertEquals(1, upf.get("donants").asInt());             // only donations that scored
        assertEquals(2, upf.get("donacions").asInt());           // validated donations of the course
        assertEquals(0, new BigDecimal("0.90").compareTo(upf.get("litresTotals").decimalValue()));
        assertEquals("UPF", upf.get("sigla").asText());
        assertTrue(upf.get("numEstudiants").asInt() > 0);

        JsonNode empty = row(rows, 13);
        assertEquals(0, BigDecimal.ZERO.compareTo(empty.get("puntuacio").decimalValue()));
        assertEquals(0, empty.get("donacions").asInt());
    }

    @Test
    void rankingDefaultsToTheLatestCourseWithDataWhenTheCurrentOneIsEmpty() throws Exception {
        UUID a = register(new Browser(), "anna@example.cat", 4);
        donation(a, "2026-10-14", 15, 1);
        clock.set(Instant.parse("2027-09-15T09:00:00Z")); // course 2027-2028 has no donations yet
        assertEquals("2026-2027", json.readTree(new Browser().get("/api/classificacio").body()).get("curs").asText());
        clock.set(START);

        var explicit = json.readTree(new Browser().get("/api/classificacio?curs=2025-2026").body());
        assertEquals("2025-2026", explicit.get("curs").asText());
        assertEquals(0, row(explicit.get("files"), 4).get("donacions").asInt());
    }

    @Test
    void rankingRejectsMalformedOrImpossibleCourses() throws Exception {
        for (String course : new String[]{"2026", "abcd-efgh", "2026-2028", "2026-2027; DROP"}) {
            var response = new Browser().get("/api/classificacio?curs=" + java.net.URLEncoder.encode(course, "UTF-8"));
            assertEquals(422, response.statusCode(), course);
            assertEquals("validacio", json.readTree(response.body()).get("codi").asText());
            assertEquals("curs", json.readTree(response.body()).get("camp").asText());
        }
    }

    @Test
    void generalStatisticsArePublic() throws Exception {
        UUID a = register(new Browser(), "anna@example.cat", 4);
        register(new Browser(), "pau@example.cat", 1);
        donation(a, "2026-10-14", 15, 1);
        donation(a, "2026-12-20", 0, null);
        var response = new Browser().get("/api/estadistiques/generals");
        assertEquals(200, response.statusCode());
        JsonNode g = json.readTree(response.body());
        assertEquals(2, g.get("estudiants").asInt());
        assertEquals(13, g.get("universitats").asInt());
        assertEquals(2, g.get("donacions").asInt());
        assertEquals(2, g.get("validades").asInt());
        assertEquals(0, new BigDecimal("0.90").compareTo(g.get("litres").decimalValue()));
    }

    // ---- student ----

    @Test
    void profileRequiresAStudentSession() throws Exception {
        assertEquals(401, new Browser().get("/api/me").statusCode());
        assertEquals(401, new Browser().get("/api/me/previsio").statusCode());
        Browser admin = new Browser();
        loginAdmin(admin);
        assertEquals(403, admin.get("/api/me").statusCode());
    }

    @Test
    void profileReturnsOwnDonationsUniversityAndStanding() throws Exception {
        Browser anna = new Browser();
        UUID a = register(anna, "anna@example.cat", 4);
        UUID other = register(new Browser(), "pau@example.cat", 1);
        donation(a, "2026-10-14", 15, 1);
        donation(a, "2026-12-20", 0, null);
        donation(other, "2026-11-05", 20, 2);

        var response = anna.get("/api/me");
        assertEquals(200, response.statusCode());
        JsonNode me = json.readTree(response.body());
        assertEquals("anna@example.cat", me.get("usuari").get("email").asText());
        assertEquals("estudiant", me.get("usuari").get("tipus").asText());
        assertEquals("UPF", me.get("universitat").get("sigla").asText());
        assertEquals("2026-2027", me.get("curs").asText());
        assertEquals(4, me.get("classificacio").get("id").asInt());
        assertTrue(me.get("classificacio").get("posicio").asInt() >= 1);

        JsonNode donations = me.get("donacions");
        assertEquals(2, donations.size(), "Only the student's own donations");
        assertEquals("2026-12-20", donations.get(0).get("data").asText(), "Newest first");
        assertTrue(donations.get(0).get("campanya").isNull());
        assertEquals("Hospital del Mar", donations.get(0).get("punt").get("nom").asText());
        assertTrue(donations.get(0).get("validada").asBoolean());
        JsonNode scored = donations.get(1);
        assertEquals("Campanya de tardor", scored.get("campanya").get("nom").asText());
        assertEquals(0, new BigDecimal("1.5").compareTo(scored.get("campanya").get("multiplicador").decimalValue()));
        assertEquals(0, new BigDecimal("15").compareTo(scored.get("puntsGenerats").decimalValue()));
        assertEquals(0, new BigDecimal("0.45").compareTo(scored.get("litres").decimalValue()));
        assertFalse(response.body().contains("secret"));
        assertFalse(response.body().contains("pau@example.cat"), "Never another person's data");
    }

    @Test
    void forecastSaysWhetherTheNextDonationWillScoreAndWhichCampaignApplies() throws Exception {
        Browser anna = new Browser();
        UUID a = register(anna, "anna@example.cat", 4);

        JsonNode before = json.readTree(anna.get("/api/me/previsio?data=2026-11-10").body());
        assertTrue(before.get("primera").asBoolean());
        assertEquals("Campanya de novembre", before.get("campanya").get("nom").asText());
        assertEquals(0, new BigDecimal("2").compareTo(before.get("campanya").get("multiplicador").decimalValue()));

        JsonNode noCampaign = json.readTree(anna.get("/api/me/previsio?data=2026-09-10").body());
        assertTrue(noCampaign.get("primera").asBoolean());
        assertTrue(noCampaign.get("campanya").isNull());

        donation(a, "2026-10-14", 15, 1);
        assertFalse(json.readTree(anna.get("/api/me/previsio?data=2026-11-10").body()).get("primera").asBoolean());
        assertTrue(json.readTree(anna.get("/api/me/previsio?data=2027-09-10").body()).get("primera").asBoolean(),
                "A new academic year starts on 1 September");

        // Without a date the server's own date is used (2027-01-20: no campaign, already donated this course).
        JsonNode today = json.readTree(anna.get("/api/me/previsio").body());
        assertFalse(today.get("primera").asBoolean());
        assertTrue(today.get("campanya").isNull());

        var bad = anna.get("/api/me/previsio?data=ahir");
        assertEquals(422, bad.statusCode());
        assertEquals("data", json.readTree(bad.body()).get("camp").asText());
    }

    // ---- administrator ----

    @Test
    void adminEndpointsAreClosedToAnonymousAndStudents() throws Exception {
        Browser anonymous = new Browser();
        assertEquals(401, anonymous.get("/api/estadistiques").statusCode());
        assertEquals(401, anonymous.post("/api/campanyes", campaign("Nova", "2027-03-01", "2027-03-10", 2)).statusCode());

        Browser student = new Browser();
        register(student, "anna@example.cat", 4);
        assertEquals(403, student.get("/api/estadistiques").statusCode());
        assertEquals(403, student.post("/api/campanyes", campaign("Nova", "2027-03-01", "2027-03-10", 2)).statusCode());
        assertEquals(403, student.patch("/api/campanyes/1", Map.of("activa", false)).statusCode());
        assertEquals(4, jdbc.queryForObject("SELECT count(*) FROM campaigns", Integer.class));
    }

    @Test
    void adminStatisticsCombineRankingCampaignsAndMonths() throws Exception {
        UUID a = register(new Browser(), "anna@example.cat", 4);
        donation(a, "2026-10-14", 15, 1);
        donation(a, "2026-12-20", 0, null);
        Browser admin = new Browser();
        loginAdmin(admin);

        var response = admin.get("/api/estadistiques");
        assertEquals(200, response.statusCode());
        JsonNode s = json.readTree(response.body());
        assertEquals("2026-2027", s.get("curs").asText());
        assertEquals(2, s.get("generals").get("validades").asInt());
        assertEquals(13, s.get("perUniversitat").size());
        assertTrue(s.get("perUniversitat").get(0).has("registrats"));

        JsonNode byCampaign = s.get("perCampanya");
        assertEquals("Sense campanya", byCampaign.get(0).get("nom").asText());
        assertEquals(1, byCampaign.get(0).get("n").asInt());
        assertEquals(5, byCampaign.size(), "No campaign + the four seeded ones");
        assertEquals("Campanya de tardor", byCampaign.get(1).get("nom").asText());
        assertEquals(1, byCampaign.get(1).get("n").asInt());

        JsonNode byMonth = s.get("perMes");
        assertEquals(2, byMonth.size());
        assertEquals("2026-10", byMonth.get(0).get("mes").asText());
        assertEquals("2026-12", byMonth.get(1).get("mes").asText());
    }

    @Test
    void adminCreatesAndTogglesCampaignsAndTheyAffectNewDonationsForecast() throws Exception {
        Browser admin = new Browser();
        loginAdmin(admin);
        var created = admin.post("/api/campanyes", campaign("  Campanya de gener ", "2027-01-15", "2027-01-31", 3));
        assertEquals(201, created.statusCode(), created.body());
        JsonNode c = json.readTree(created.body());
        assertEquals("Campanya de gener", c.get("nom").asText());
        assertTrue(c.get("activa").asBoolean());
        assertEquals(0, new BigDecimal("3").compareTo(c.get("multiplicador").decimalValue()));
        long id = c.get("id").asLong();
        assertTrue(id > 4);

        Browser anna = new Browser();
        register(anna, "anna@example.cat", 4);
        assertEquals("Campanya de gener",
                json.readTree(anna.get("/api/me/previsio?data=2027-01-20").body()).get("campanya").get("nom").asText());

        var off = admin.patch("/api/campanyes/" + id, Map.of("activa", false));
        assertEquals(200, off.statusCode(), off.body());
        assertFalse(json.readTree(off.body()).get("activa").asBoolean());
        assertTrue(json.readTree(anna.get("/api/me/previsio?data=2027-01-20").body()).get("campanya").isNull());
        assertTrue(json.readTree(new Browser().get("/api/campanyes").body()).toString().contains("Campanya de gener"),
                "Inactive campaigns stay in the public list, flagged as inactive");

        assertEquals(404, admin.patch("/api/campanyes/9999", Map.of("activa", true)).statusCode());
        assertEquals(422, admin.patch("/api/campanyes/" + id, Map.of()).statusCode());
    }

    @Test
    void campaignValidationReportsTheFieldTheWebFormUses() throws Exception {
        Browser admin = new Browser();
        loginAdmin(admin);
        assertField(admin, campaign(" ", "2027-03-01", "2027-03-10", 2), "nom");
        assertField(admin, campaign("X", null, "2027-03-10", 2), "inici");
        assertField(admin, campaign("X", "2027-03-01", null, 2), "fi");
        assertField(admin, campaign("X", "2027-03-10", "2027-03-01", 2), "fi");
        assertField(admin, campaign("X", "2027-03-01", "2027-03-10", 0.5), "mult");
        assertField(admin, campaign("X", "2027-03-01", "2027-03-10", 5.5), "mult");
        assertField(admin, campaign("X".repeat(201), "2027-03-01", "2027-03-10", 2), "nom");
        assertEquals(4, jdbc.queryForObject("SELECT count(*) FROM campaigns", Integer.class));
    }

    // ---- helpers ----

    private void assertField(Browser admin, Map<String, Object> payload, String field) throws Exception {
        var response = admin.post("/api/campanyes", payload);
        assertEquals(422, response.statusCode(), payload + " -> " + response.body());
        JsonNode error = json.readTree(response.body());
        assertEquals("validacio", error.get("codi").asText());
        assertEquals(field, error.get("camp").asText(), response.body());
    }

    private static Map<String, Object> campaign(String name, String from, String to, double multiplier) {
        var payload = new LinkedHashMap<String, Object>();
        payload.put("nom", name);
        payload.put("dataInici", from);
        payload.put("dataFi", to);
        payload.put("multiplicador", multiplier);
        payload.put("descripcio", "Prova");
        return payload;
    }

    private BigDecimal score(int points, long universityId) {
        int students = jdbc.queryForObject("SELECT student_count FROM universities WHERE id = ?", Integer.class, universityId);
        return BigDecimal.valueOf(points).multiply(BigDecimal.valueOf(1000))
                .divide(BigDecimal.valueOf(students), 2, RoundingMode.HALF_UP);
    }

    private static JsonNode row(JsonNode rows, int universityId) {
        for (JsonNode row : rows) if (row.get("id").asInt() == universityId) return row;
        throw new AssertionError("University " + universityId + " not in ranking");
    }

    private void donation(UUID student, String date, int points, Integer campaignId) {
        jdbc.update("INSERT INTO donations (donated_on, liters, points, validated, validated_at, student_id, point_id, campaign_id) "
                + "VALUES (?::date, 0.45, ?, TRUE, now(), ?, 1, ?)", date, points, student, campaignId);
    }

    private UUID register(Browser browser, String email, int universityId) throws Exception {
        var payload = new LinkedHashMap<String, Object>();
        payload.put("nom", "Anna");
        payload.put("cognom", "Garcia");
        payload.put("email", email);
        payload.put("contrasenya", PASSWORD);
        payload.put("universitatId", universityId);
        var response = browser.post("/api/auth/registre", payload);
        assertEquals(201, response.statusCode(), response.body());
        return UUID.fromString(json.readTree(response.body()).get("id").asText());
    }

    private void loginAdmin(Browser browser) throws Exception {
        jdbc.update("INSERT INTO users (id, email, password_hash, role, enabled, created_at) "
                + "VALUES (?, 'admin@example.cat', ?, 'ADMIN', TRUE, now()) ON CONFLICT (email) DO NOTHING",
                UUID.randomUUID(), passwords.encode(PASSWORD));
        var response = browser.post("/api/auth/login", Map.of("email", "admin@example.cat", "contrasenya", PASSWORD));
        assertEquals(200, response.statusCode(), response.body());
        assertEquals("admin", json.readTree(response.body()).get("tipus").asText());
    }

    private record Csrf(String header, String token) { }

    private class Browser {
        private final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        private final HttpClient client = HttpClient.newBuilder().cookieHandler(cookies)
                .connectTimeout(Duration.ofSeconds(10)).build();

        HttpResponse<String> get(String path) throws Exception {
            return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .timeout(Duration.ofSeconds(20)).GET().build(), HttpResponse.BodyHandlers.ofString());
        }

        Csrf csrf() throws Exception {
            var token = json.readTree(get("/api/auth/csrf").body());
            return new Csrf(token.get("headerName").asText(), token.get("token").asText());
        }

        HttpResponse<String> post(String path, Object payload) throws Exception {
            return send("POST", path, payload);
        }

        HttpResponse<String> patch(String path, Object payload) throws Exception {
            return send("PATCH", path, payload);
        }

        private HttpResponse<String> send(String method, String path, Object payload) throws Exception {
            Csrf token = csrf();
            var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .timeout(Duration.ofSeconds(20)).header("Content-Type", "application/json")
                    .header(token.header(), token.token())
                    .method(method, HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)));
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
