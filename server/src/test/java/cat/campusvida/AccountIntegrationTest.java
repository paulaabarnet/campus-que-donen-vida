package cat.campusvida;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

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
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Password recovery, the donor's own account, and the administrator's people and university management. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
@Import(AccountIntegrationTest.ClockConfig.class)
class AccountIntegrationTest {
    private static final String PASSWORD = "CampusTest-2026!";
    private static final String NEW_PASSWORD = "UnaAltra-2027!";
    private static final Instant START = Instant.parse("2027-01-20T09:00:00Z");
    private static final Pattern TOKEN = Pattern.compile("restablir\\.html#token=([A-Za-z0-9_-]{20,})");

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

    @MockitoBean JavaMailSender mail;
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwords;
    @Autowired JsonMapper json;
    @Autowired TestClock clock;

    @BeforeEach
    void cleanDatabase() {
        clock.set(START);
        reset(mail);
        jdbc.update("DELETE FROM donations");
        jdbc.update("DELETE FROM student_profiles");
        jdbc.update("DELETE FROM users");
        jdbc.update("DELETE FROM universities WHERE id > 13");
    }

    // ---- password recovery ----

    @Test
    void recoveryMailsASingleUseLinkThatResetsThePassword() throws Exception {
        register(new Browser(), "anna@example.cat", 4);
        assertEquals(202, new Browser().post("/api/auth/recuperar", Map.of("email", " ANNA@example.cat ")).statusCode());

        SimpleMailMessage message = sentMail();
        assertArrayEquals(new String[]{"anna@example.cat"}, message.getTo());
        String token = token(message);
        assertFalse(jdbc.queryForList("SELECT token_hash FROM password_reset_tokens", String.class).contains(token),
                "Only a hash of the token is stored");

        var reset = new Browser().post("/api/auth/restablir", Map.of("token", token, "contrasenya", NEW_PASSWORD));
        assertEquals(204, reset.statusCode(), reset.body());
        assertEquals(401, login(new Browser(), "anna@example.cat", PASSWORD).statusCode());
        assertEquals(200, login(new Browser(), "anna@example.cat", NEW_PASSWORD).statusCode());

        var reused = new Browser().post("/api/auth/restablir", Map.of("token", token, "contrasenya", "Tercera-2028!"));
        assertEquals(422, reused.statusCode());
        assertEquals("token", json.readTree(reused.body()).get("camp").asText());
    }

    @Test
    void unknownEmailsGetTheSameAnswerAndNoMail() throws Exception {
        register(new Browser(), "anna@example.cat", 4);
        var known = new Browser().post("/api/auth/recuperar", Map.of("email", "anna@example.cat"));
        var unknown = new Browser().post("/api/auth/recuperar", Map.of("email", "ningu@example.cat"));
        assertEquals(202, known.statusCode());
        assertEquals(202, unknown.statusCode());
        assertEquals(known.body(), unknown.body());
        verify(mail, times(1)).send(any(SimpleMailMessage.class));

        var bad = new Browser().post("/api/auth/recuperar", Map.of("email", "no-es-un-correu"));
        assertEquals(422, bad.statusCode());
        assertEquals("email", json.readTree(bad.body()).get("camp").asText());
    }

    @Test
    void linksExpireAndOnlyTheNewestOneWorks() throws Exception {
        register(new Browser(), "anna@example.cat", 4);
        new Browser().post("/api/auth/recuperar", Map.of("email", "anna@example.cat"));
        String first = token(sentMail());
        reset(mail);
        new Browser().post("/api/auth/recuperar", Map.of("email", "anna@example.cat"));
        verify(mail, never()).send(any(SimpleMailMessage.class)); // at most one mail per minute and account
        clock.advance(Duration.ofMinutes(2));
        new Browser().post("/api/auth/recuperar", Map.of("email", "anna@example.cat"));
        String second = token(sentMail());
        assertNotEquals(first, second);
        assertEquals(422, new Browser().post("/api/auth/restablir", Map.of("token", first, "contrasenya", NEW_PASSWORD)).statusCode(),
                "Asking again invalidates the previous link");

        clock.advance(Duration.ofMinutes(31));
        assertEquals(422, new Browser().post("/api/auth/restablir", Map.of("token", second, "contrasenya", NEW_PASSWORD)).statusCode(),
                "Links last 30 minutes");
        assertEquals(200, login(new Browser(), "anna@example.cat", PASSWORD).statusCode());
    }

    @Test
    void resetValidatesTheNewPasswordWithoutSpendingTheLink() throws Exception {
        register(new Browser(), "anna@example.cat", 4);
        new Browser().post("/api/auth/recuperar", Map.of("email", "anna@example.cat"));
        String token = token(sentMail());
        var weak = new Browser().post("/api/auth/restablir", Map.of("token", token, "contrasenya", "curta"));
        assertEquals(422, weak.statusCode());
        assertEquals("contrasenya", json.readTree(weak.body()).get("camp").asText());
        assertEquals(204, new Browser().post("/api/auth/restablir", Map.of("token", token, "contrasenya", NEW_PASSWORD)).statusCode());
    }

    @Test
    void aMailFailureDoesNotRevealAnythingToTheCaller() throws Exception {
        register(new Browser(), "anna@example.cat", 4);
        doThrow(new MailSendException("smtp down")).when(mail).send(any(SimpleMailMessage.class));
        assertEquals(202, new Browser().post("/api/auth/recuperar", Map.of("email", "anna@example.cat")).statusCode());
    }

    // ---- the donor's own account ----

    @Test
    void studentEditsNameAndUniversityUntilTheFirstDonation() throws Exception {
        Browser anna = new Browser();
        UUID id = register(anna, "anna@example.cat", 4);
        var updated = anna.send("PATCH", "/api/me", profile(" Anna Maria ", "Puig", 1));
        assertEquals(200, updated.statusCode(), updated.body());
        JsonNode user = json.readTree(updated.body());
        assertEquals("Anna Maria", user.get("nom").asText());
        assertEquals(1, user.get("universitatId").asInt());

        assertField(anna.send("PATCH", "/api/me", profile("", "Puig", 1)), "nom");
        assertField(anna.send("PATCH", "/api/me", profile("Anna", "Puig", 999)), "universitat");

        donation(id, "2026-11-05");
        var locked = anna.send("PATCH", "/api/me", profile("Anna", "Puig", 4));
        assertField(locked, "universitat");
        assertEquals(1, jdbc.queryForObject("SELECT university_id FROM student_profiles WHERE user_id = ?", Integer.class, id));
        assertEquals(200, anna.send("PATCH", "/api/me", profile("Anna", "Puig Serra", 1)).statusCode(),
                "The name can still change after donating");
    }

    @Test
    void changingThePasswordNeedsTheCurrentOne() throws Exception {
        Browser anna = new Browser();
        register(anna, "anna@example.cat", 4);
        var wrong = anna.send("POST", "/api/me/contrasenya", Map.of("actual", "NoEsAquesta-1", "nova", NEW_PASSWORD));
        assertEquals(422, wrong.statusCode());
        assertEquals("credencials", json.readTree(wrong.body()).get("codi").asText());
        assertEquals("actual", json.readTree(wrong.body()).get("camp").asText());
        assertField(anna.send("POST", "/api/me/contrasenya", Map.of("actual", PASSWORD, "nova", "curta")), "nova");

        assertEquals(204, anna.send("POST", "/api/me/contrasenya", Map.of("actual", PASSWORD, "nova", NEW_PASSWORD)).statusCode());
        assertEquals(200, login(new Browser(), "anna@example.cat", NEW_PASSWORD).statusCode());
    }

    @Test
    void exportContainsOnlyTheStudentsOwnData() throws Exception {
        Browser anna = new Browser();
        UUID id = register(anna, "anna@example.cat", 4);
        UUID other = register(new Browser(), "pau@example.cat", 1);
        donation(id, "2026-11-05");
        donation(other, "2026-11-06");
        var response = anna.get("/api/me/exportacio");
        assertEquals(200, response.statusCode());
        JsonNode export = json.readTree(response.body());
        assertEquals("anna@example.cat", export.get("persona").get("email").asText());
        assertEquals("UPF", export.get("universitat").get("sigla").asText());
        assertEquals(1, export.get("donacions").size());
        assertEquals("2026-11-05", export.get("donacions").get(0).get("data").asText());
        assertEquals("Hospital del Mar", export.get("donacions").get(0).get("punt").asText());
        assertFalse(export.get("exportatEl").asText().isBlank());
        assertFalse(response.body().contains("pau@example.cat"));
        assertFalse(response.body().contains("password"));
    }

    @Test
    void deletingTheAccountRemovesEverythingAndEndsTheSession() throws Exception {
        Browser anna = new Browser();
        UUID id = register(anna, "anna@example.cat", 4);
        donation(id, "2026-11-05");
        var deleted = anna.send("DELETE", "/api/me", null);
        assertEquals(204, deleted.statusCode(), deleted.body());
        assertEquals(401, anna.get("/api/auth/me").statusCode());
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM users WHERE id = ?", Integer.class, id));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM donations", Integer.class));
        assertEquals(401, login(new Browser(), "anna@example.cat", PASSWORD).statusCode());
    }

    @Test
    void accountEndpointsAreOnlyForStudents() throws Exception {
        Browser anonymous = new Browser();
        assertEquals(401, anonymous.get("/api/me/exportacio").statusCode());
        assertEquals(401, anonymous.send("DELETE", "/api/me", null).statusCode());
        Browser admin = admin();
        assertEquals(403, admin.send("PATCH", "/api/me", profile("A", "B", 1)).statusCode());
        assertEquals(403, admin.send("DELETE", "/api/me", null).statusCode());
    }

    // ---- administrator: people ----

    @Test
    void adminSearchesSortsAndPagesPeople() throws Exception {
        UUID anna = register(new Browser(), "anna@example.cat", 4, "Anna", "Puig");
        register(new Browser(), "pau@example.cat", 1, "Pau", "Àlvarez");
        register(new Browser(), "jordi@example.cat", 4, "Jordi", "Serra");
        donation(anna, "2026-11-05");
        Browser admin = admin();

        JsonNode all = json.readTree(admin.get("/api/estudiants?ordre=cognom&direccio=asc&pagina=1&mida=2").body());
        assertEquals(3, all.get("total").asInt());
        assertEquals(2, all.get("items").size());
        assertEquals("Àlvarez", all.get("items").get(0).get("cognom").asText(), "Accents sort with their letter");
        assertEquals("Puig", all.get("items").get(1).get("cognom").asText());

        JsonNode search = json.readTree(admin.get("/api/estudiants?q=alvarez").body());
        assertEquals(1, search.get("total").asInt(), "Search ignores accents and case");
        JsonNode byUniversity = json.readTree(admin.get("/api/estudiants?universitatId=4&ordre=donacions&direccio=desc").body());
        assertEquals(2, byUniversity.get("total").asInt());
        JsonNode first = byUniversity.get("items").get(0);
        assertEquals("anna@example.cat", first.get("email").asText());
        assertEquals(1, first.get("donacions").asInt());
        assertEquals("2026-11-05", first.get("ultimaDonacio").asText());
        assertEquals("UPF", first.get("universitatSigla").asText());

        assertEquals(422, admin.get("/api/estudiants?ordre=password_hash").statusCode(), "Only known columns can sort");
        assertEquals(422, admin.get("/api/estudiants?direccio=sideways").statusCode());

        JsonNode detail = json.readTree(admin.get("/api/estudiants/" + anna).body());
        assertEquals("anna@example.cat", detail.get("estudiant").get("email").asText());
        assertEquals("UPF", detail.get("universitat").get("sigla").asText());
        assertEquals(1, detail.get("donacions").size());
        assertEquals(404, admin.get("/api/estudiants/" + UUID.randomUUID()).statusCode());
    }

    @Test
    void adminExportsPeopleAsExcelFriendlySafeCsv() throws Exception {
        UUID id = register(new Browser(), "anna@example.cat", 4, "=HYPERLINK(\"x\")", "Puig; \"Serra\"");
        donation(id, "2026-11-05");
        var response = admin().get("/api/estudiants/exportacio.csv");
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("text/csv"));
        String csv = response.body();
        assertTrue(csv.startsWith("﻿Nom;Cognoms;Correu;Universitat;Data d'alta;Donacions validades\r\n"), csv);
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"x\"\")\""), "Formulas are neutralised: " + csv);
        assertTrue(csv.contains("\"Puig; \"\"Serra\"\"\""));
        assertTrue(csv.contains("\"anna@example.cat\";\"Universitat Pompeu Fabra\""));
        assertTrue(csv.trim().endsWith("\"1\""));
    }

    @Test
    void peopleManagementIsOnlyForAdministrators() throws Exception {
        Browser student = new Browser();
        UUID id = register(student, "anna@example.cat", 4);
        assertEquals(403, student.get("/api/estudiants").statusCode());
        assertEquals(403, student.get("/api/estudiants/" + id).statusCode());
        assertEquals(403, student.get("/api/estudiants/exportacio.csv").statusCode());
        assertEquals(401, new Browser().get("/api/estudiants").statusCode());
    }

    // ---- administrator: universities ----

    @Test
    void adminAddsAndEditsUniversities() throws Exception {
        Browser admin = admin();
        var created = admin.send("POST", "/api/universitats", university(null, "Universitat Nova", "UNOVA", "Manresa", 3200));
        assertEquals(201, created.statusCode(), created.body());
        JsonNode u = json.readTree(created.body());
        long id = u.get("id").asLong();
        assertEquals(14, id);
        assertFalse(u.get("estudiantsOrientatius").asBoolean(), "A figure entered by staff is not an estimate");

        var edited = admin.send("PUT", "/api/universitats/4", university(4L, "Universitat Pompeu Fabra", "UPF", "Barcelona", 19000));
        assertEquals(200, edited.statusCode(), edited.body());
        assertEquals(19000, json.readTree(edited.body()).get("numEstudiants").asInt());
        assertEquals(19000, jdbc.queryForObject("SELECT student_count FROM universities WHERE id = 4", Integer.class));

        assertField(admin.send("POST", "/api/universitats", university(null, "Una altra", "upf", "", 10)), "sigla");
        assertField(admin.send("POST", "/api/universitats", university(null, "", "XX", "", 10)), "nom");
        assertField(admin.send("POST", "/api/universitats", university(null, "Zero", "ZZ", "", 0)), "numEstudiants");
        assertEquals(404, admin.send("PUT", "/api/universitats/999", university(999L, "No", "NO", "", 10)).statusCode());

        Browser student = new Browser();
        register(student, "anna@example.cat", 4);
        assertEquals(403, student.send("POST", "/api/universitats", university(null, "X", "XQ", "", 10)).statusCode());
        assertEquals(403, student.send("PUT", "/api/universitats/4", university(4L, "X", "UPF", "", 10)).statusCode());
        assertEquals(14, jdbc.queryForObject("SELECT count(*) FROM universities", Integer.class));
    }

    // ---- previous winners ----

    @Test
    void previousWinnersComeFromTheDatabase() throws Exception {
        var response = new Browser().get("/api/guanyadores");
        assertEquals(200, response.statusCode());
        JsonNode winners = json.readTree(response.body());
        assertEquals(3, winners.size());
        assertEquals("2023-2024", winners.get(0).get("curs").asText());
        assertEquals(2, winners.get(0).get("universitatId").asInt());
        assertEquals("2025-2026", winners.get(2).get("curs").asText());
    }

    // ---- helpers ----

    private SimpleMailMessage sentMail() {
        var captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail, times(1)).send(captor.capture());
        return captor.getValue();
    }

    private static String token(SimpleMailMessage message) {
        var matcher = TOKEN.matcher(message.getText());
        assertTrue(matcher.find(), message.getText());
        return matcher.group(1);
    }

    private void assertField(HttpResponse<String> response, String field) throws Exception {
        assertEquals(422, response.statusCode(), response.body());
        assertEquals(field, json.readTree(response.body()).get("camp").asText(), response.body());
    }

    private static Map<String, Object> profile(String name, String surname, int universityId) {
        var payload = new LinkedHashMap<String, Object>();
        payload.put("nom", name);
        payload.put("cognom", surname);
        payload.put("universitatId", universityId);
        return payload;
    }

    private static Map<String, Object> university(Long id, String name, String abbreviation, String city, int students) {
        var payload = new LinkedHashMap<String, Object>();
        payload.put("id", id);
        payload.put("nom", name);
        payload.put("sigla", abbreviation);
        payload.put("ciutat", city);
        payload.put("numEstudiants", students);
        return payload;
    }

    private void donation(UUID student, String date) {
        jdbc.update("INSERT INTO donations (donated_on, liters, points, validated, validated_at, student_id, point_id) "
                + "VALUES (?::date, 0.45, 10, TRUE, now(), ?, 1)", date, student);
    }

    private UUID register(Browser browser, String email, int universityId) throws Exception {
        return register(browser, email, universityId, "Anna", "Garcia");
    }

    private UUID register(Browser browser, String email, int universityId, String name, String surname) throws Exception {
        var payload = profile(name, surname, universityId);
        payload.put("email", email);
        payload.put("contrasenya", PASSWORD);
        var response = browser.send("POST", "/api/auth/registre", payload);
        assertEquals(201, response.statusCode(), response.body());
        return UUID.fromString(json.readTree(response.body()).get("id").asText());
    }

    private HttpResponse<String> login(Browser browser, String email, String password) throws Exception {
        return browser.send("POST", "/api/auth/login", Map.of("email", email, "contrasenya", password));
    }

    private Browser admin() throws Exception {
        jdbc.update("INSERT INTO users (id, email, password_hash, role, enabled, created_at) "
                + "VALUES (?, 'admin@example.cat', ?, 'ADMIN', TRUE, now()) ON CONFLICT (email) DO NOTHING",
                UUID.randomUUID(), passwords.encode(PASSWORD));
        Browser browser = new Browser();
        assertEquals(200, login(browser, "admin@example.cat", PASSWORD).statusCode());
        return browser;
    }

    private class Browser {
        private final HttpClient client = HttpClient.newBuilder()
                .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL)).connectTimeout(Duration.ofSeconds(10)).build();

        HttpResponse<String> get(String path) throws Exception {
            return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .timeout(Duration.ofSeconds(20)).GET().build(), HttpResponse.BodyHandlers.ofString());
        }

        HttpResponse<String> post(String path, Object payload) throws Exception {
            return send("POST", path, payload);
        }

        HttpResponse<String> send(String method, String path, Object payload) throws Exception {
            JsonNode csrf = json.readTree(get("/api/auth/csrf").body());
            var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .timeout(Duration.ofSeconds(20)).header("Content-Type", "application/json")
                    .header(csrf.get("headerName").asText(), csrf.get("token").asText())
                    .method(method, payload == null ? HttpRequest.BodyPublishers.noBody()
                            : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)));
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
