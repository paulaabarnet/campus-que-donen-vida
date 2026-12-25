package cat.campusvida;

import cat.campusvida.application.AdminProvisioningService;
import cat.campusvida.bootstrap.ProvisionAdmin;
import cat.campusvida.domain.Role;
import cat.campusvida.persistence.StudentProfileRepository;
import cat.campusvida.persistence.UserRepository;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers(disabledWithoutDocker = true)
class AuthenticationIntegrationTest {
    private static final String PASSWORD = "CampusTest-2026!";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @LocalServerPort
    int port;

    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired StudentProfileRepository profiles;
    @Autowired PasswordEncoder passwords;
    @Autowired AdminProvisioningService provisioning;
    @Autowired EntityManagerFactory entityManagerFactory;
    @Autowired JsonMapper json;

    @BeforeEach
    void clearAccounts() {
        jdbc.update("DELETE FROM student_profiles");
        jdbc.update("DELETE FROM users");
    }

    @Test
    void migrationsJpaAndUniversityCatalogUseRealPostgres() throws Exception {
        assertTrue(jdbc.queryForObject("SELECT version()", String.class).startsWith("PostgreSQL"));
        assertTrue(entityManagerFactory.isOpen());
        assertEquals(6, jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE success", Integer.class));
        var response = new Browser(port).get("/api/universitats");
        assertEquals(200, response.statusCode());
        JsonNode catalog = json.readTree(response.body());
        assertEquals(13, catalog.size());
        assertEquals(4, catalog.get(3).get("id").asInt());
        assertEquals("UPF", catalog.get(3).get("sigla").asText());
        assertTrue(catalog.get(3).get("estudiantsOrientatius").asBoolean());
        assertEquals(0, users.count(), "No default or demonstration accounts may be seeded");
    }

    @Test
    void registrationCommitsBothRecordsAndStartsACredentialFreeRotatedSession() throws Exception {
        Browser browser = new Browser(port);
        Csrf csrf = browser.csrf();
        String oldSession = browser.sessionId();
        var response = browser.post("/api/auth/registre", registration(" ANNA@EXAMPLE.CAT "), csrf);
        assertEquals(201, response.statusCode(), response.body());
        assertEquals("/api/auth/me", response.headers().firstValue("location").orElseThrow());
        JsonNode user = json.readTree(response.body());
        UUID id = UUID.fromString(user.get("id").asText());
        assertEquals("Anna", user.get("nom").asText());
        assertEquals("Garcia", user.get("cognom").asText());
        assertEquals("anna@example.cat", user.get("email").asText());
        assertEquals("estudiant", user.get("tipus").asText());
        assertEquals(4, user.get("universitatId").asInt());
        assertFalse(response.body().contains("password"));
        assertFalse(response.body().contains("contrasenya"));
        assertFalse(response.body().contains(PASSWORD));
        assertFalse(response.body().contains("bcrypt"));
        var stored = users.findById(id).orElseThrow();
        assertEquals(Role.STUDENT, stored.getRole());
        assertTrue(passwords.matches(PASSWORD, stored.getPasswordHash()));
        assertNotEquals(PASSWORD, stored.getPasswordHash());
        assertEquals("Garcia", profiles.findById(id).orElseThrow().getLastName());
        assertEquals(1, users.count());
        assertEquals(1, profiles.count());
        assertNotEquals(oldSession, browser.sessionId());
        String setCookie = response.headers().allValues("set-cookie").toString();
        assertTrue(setCookie.contains("HttpOnly"));
        assertTrue(setCookie.contains("SameSite=Lax"));
        assertEquals(user, json.readTree(browser.get("/api/auth/me").body()));
    }

    @Test
    void normalizedEmailDuplicatesAreRejectedWithoutAPartialAccount() throws Exception {
        assertEquals(201, new Browser(port).post("/api/auth/registre", registration("anna@example.cat")).statusCode());
        Browser other = new Browser(port);
        var duplicate = other.post("/api/auth/registre", registration(" ANNA@EXAMPLE.CAT "));
        assertEquals(409, duplicate.statusCode());
        assertEquals("email", json.readTree(duplicate.body()).get("camp").asText());
        assertEquals("correu-duplicat", json.readTree(duplicate.body()).get("codi").asText());
        assertEquals(1, users.count());
        assertEquals(1, profiles.count());
        assertEquals(401, other.get("/api/auth/me").statusCode());
    }

    static Stream<Arguments> invalidRegistrationFields() {
        return Stream.of(
                Arguments.of("nom", "  "), Arguments.of("nom", "a".repeat(101)),
                Arguments.of("cognom", ""), Arguments.of("email", "not-an-email"),
                Arguments.of("email", "a@b"), Arguments.of("email", "a".repeat(255) + "@example.cat"),
                Arguments.of("contrasenya", "short"), Arguments.of("contrasenya", " ".repeat(8)),
                Arguments.of("contrasenya", "a".repeat(73)), Arguments.of("contrasenya", "界".repeat(25)),
                Arguments.of("universitatId", 0), Arguments.of("universitatId", 999999));
    }

    @ParameterizedTest
    @MethodSource("invalidRegistrationFields")
    void invalidDataDoesNotCreateAccounts(String field, Object value) throws Exception {
        var payload = registration("invalid@example.cat");
        payload.put(field, value);
        var response = new Browser(port).post("/api/auth/registre", payload);
        assertEquals(422, response.statusCode(), response.body());
        assertEquals("validacio", json.readTree(response.body()).get("codi").asText());
        assertEquals(0, users.count());
        assertEquals(0, profiles.count());
    }

    @Test
    void missingFieldsAndMalformedJsonAreSafeErrors() throws Exception {
        var payload = registration("missing@example.cat");
        payload.remove("universitatId");
        assertEquals(422, new Browser(port).post("/api/auth/registre", payload).statusCode());
        Browser browser = new Browser(port);
        assertEquals(400, browser.postRaw("/api/auth/registre", "{", browser.csrf()).statusCode());
        assertEquals(0, users.count());
    }

    @ParameterizedTest
    @ValueSource(strings = {"role", "enabled", "id", "createdAt", "tipus"})
    void serverManagedAndUnknownFieldsCannotBeSupplied(String field) throws Exception {
        var payload = registration("attack@example.cat");
        payload.put(field, "ADMIN");
        var response = new Browser(port).post("/api/auth/registre", payload);
        assertEquals(400, response.statusCode(), response.body());
        assertFalse(response.body().contains(PASSWORD));
        assertFalse(response.body().contains("ADMIN"));
        assertEquals(0, users.count());
    }

    @Test
    void passwordAtTheUtf8ByteBoundaryIsNotTruncated() throws Exception {
        String password = "界".repeat(24); // 24 code points, exactly 72 UTF-8 bytes.
        var payload = registration("unicode@example.cat");
        payload.put("contrasenya", password);
        assertEquals(201, new Browser(port).post("/api/auth/registre", payload).statusCode());
        assertEquals(200, new Browser(port).post("/api/auth/login",
                Map.of("email", "unicode@example.cat", "contrasenya", password)).statusCode());
        assertEquals(401, new Browser(port).post("/api/auth/login",
                Map.of("email", "unicode@example.cat", "contrasenya", password + "a")).statusCode());
    }

    @Test
    void loginAndLogoutRotateAndInvalidateTheSession() throws Exception {
        assertEquals(201, new Browser(port).post("/api/auth/registre", registration("login@example.cat")).statusCode());
        Browser browser = new Browser(port);
        assertEquals(401, browser.get("/api/auth/me").statusCode());
        Csrf csrf = browser.csrf();
        String before = browser.sessionId();
        var login = browser.post("/api/auth/login", Map.of("email", " LOGIN@EXAMPLE.CAT ", "contrasenya", PASSWORD), csrf);
        assertEquals(200, login.statusCode(), login.body());
        String authenticatedSession = browser.sessionId();
        assertNotEquals(before, authenticatedSession);
        assertEquals(200, browser.get("/api/auth/me").statusCode());
        var logout = browser.post("/api/auth/logout", null);
        assertEquals(204, logout.statusCode());
        assertEquals(401, browser.get("/api/auth/me").statusCode());
        assertTrue(logout.headers().allValues("set-cookie").stream().flatMap(header -> HttpCookie.parse(header).stream())
                .anyMatch(cookie -> "CDV_SESSION".equals(cookie.getName()) && cookie.getMaxAge() == 0));
        try (var client = HttpClient.newHttpClient()) {
            var replay = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/me"))
                    .header("Cookie", "CDV_SESSION=" + authenticatedSession).GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(401, replay.statusCode());
        }
    }

    @Test
    void wrongUnknownAndDisabledCredentialsHaveTheSamePublicError() throws Exception {
        Browser original = new Browser(port);
        assertEquals(201, original.post("/api/auth/registre", registration("known@example.cat")).statusCode());
        var wrong = new Browser(port).post("/api/auth/login", Map.of("email", "known@example.cat", "contrasenya", "WrongPassword!"));
        Browser unknownBrowser = new Browser(port);
        var unknown = unknownBrowser.post("/api/auth/login", Map.of("email", "unknown@example.cat", "contrasenya", PASSWORD));
        jdbc.update("UPDATE users SET enabled = FALSE WHERE email = ?", "known@example.cat");
        var disabled = new Browser(port).post("/api/auth/login", Map.of("email", "known@example.cat", "contrasenya", PASSWORD));
        assertEquals(401, wrong.statusCode());
        assertEquals(401, unknown.statusCode());
        assertEquals(401, disabled.statusCode());
        assertEquals(wrong.body(), unknown.body());
        assertEquals(wrong.body(), disabled.body());
        assertEquals(401, unknownBrowser.get("/api/auth/me").statusCode());
        assertEquals(401, original.get("/api/auth/me").statusCode());
    }

    @Test
    void preAuthenticationCsrfTokenCannotBeReusedAfterRegistration() throws Exception {
        Browser browser = new Browser(port);
        Csrf before = browser.csrf();
        assertEquals(201, browser.post("/api/auth/registre", registration("csrf@example.cat"), before).statusCode());
        assertEquals(403, browser.post("/api/auth/logout", null, before).statusCode());
        assertEquals(200, browser.get("/api/auth/me").statusCode());
        assertEquals(204, browser.post("/api/auth/logout", null).statusCode());
    }

    @Test
    void missingOrForgedCsrfTokensCannotWriteOrLogOut() throws Exception {
        Browser browser = new Browser(port);
        assertEquals(403, browser.postRaw("/api/auth/registre", json.writeValueAsString(registration("csrf@example.cat")), null).statusCode());
        assertEquals(403, browser.post("/api/auth/login", Map.of("email", "a@example.cat", "contrasenya", PASSWORD), new Csrf("X-CSRF-TOKEN", "forged")).statusCode());
        assertEquals(0, users.count());
        assertEquals(201, browser.post("/api/auth/registre", registration("csrf@example.cat")).statusCode());
        assertEquals(403, browser.postRaw("/api/auth/logout", "", null).statusCode());
        assertEquals(403, browser.get("/api/auth/logout").statusCode());
        assertEquals(200, browser.get("/api/auth/me").statusCode());
    }

    @Test
    void identityHeadersAndForeignUserIdsCannotImpersonateAnAccount() throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var forged = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/me"))
                    .header("X-User-Id", UUID.randomUUID().toString()).header("X-User-Roles", "ADMIN")
                    .GET().build(), HttpResponse.BodyHandlers.ofString());
            assertEquals(401, forged.statusCode());
        }
        Browser own = new Browser(port);
        var registered = own.post("/api/auth/registre", registration("own@example.cat"));
        assertEquals(json.readTree(registered.body()).get("id"),
                json.readTree(own.get("/api/auth/me?id=" + UUID.randomUUID()).body()).get("id"));
    }

    @Test
    void profileInsertFailureRollsBackTheAlreadyFlushedUser() throws Exception {
        jdbc.execute("ALTER TABLE student_profiles ADD CONSTRAINT test_reject_profile CHECK (first_name <> 'Rollback')");
        try {
            var payload = registration("rollback@example.cat");
            payload.put("nom", "Rollback");
            var response = new Browser(port).post("/api/auth/registre", payload);
            assertEquals(409, response.statusCode(), response.body());
            assertEquals(0, users.count());
            assertEquals(0, profiles.count());
        } finally {
            jdbc.execute("ALTER TABLE student_profiles DROP CONSTRAINT test_reject_profile");
        }
    }

    @Test
    void simultaneousRegistrationHasExactlyOneWinner() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Callable<Integer> register = () -> {
                Browser browser = new Browser(port);
                Csrf csrf = browser.csrf();
                assertTrue(start.await(10, TimeUnit.SECONDS));
                return browser.post("/api/auth/registre", registration("race@example.cat"), csrf).statusCode();
            };
            Future<Integer> first = executor.submit(register);
            Future<Integer> second = executor.submit(register);
            start.countDown();
            var results = new ArrayList<>(List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS)));
            results.sort(Integer::compareTo);
            assertEquals(List.of(201, 409), results);
            assertEquals(1, users.count());
            assertEquals(1, profiles.count());
        }
    }

    @Test
    void postgresEnforcesEmailProfileAndUniversityConstraints() throws Exception {
        var response = new Browser(port).post("/api/auth/registre", registration("constraints@example.cat"));
        UUID id = UUID.fromString(json.readTree(response.body()).get("id").asText());
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO users SELECT ?, email, password_hash, role, enabled, created_at FROM users WHERE id = ?", UUID.randomUUID(), id));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "INSERT INTO student_profiles SELECT * FROM student_profiles WHERE user_id = ?", id));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "UPDATE student_profiles SET university_id = 999999 WHERE user_id = ?", id));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(
                "UPDATE users SET email = 'UPPER@EXAMPLE.CAT' WHERE id = ?", id));
    }

    @Test
    void initialAdministratorIsExplicitAndCanAuthenticateWithoutAStudentProfile() throws Exception {
        var application = new SpringApplication(ProvisionAdmin.ProvisioningConfiguration.class);
        application.setWebApplicationType(WebApplicationType.NONE);
        application.setAdditionalProfiles("provision-admin");
        application.setLogStartupInfo(false);
        UUID id;
        try (var context = application.run("--spring.datasource.url=" + postgres.getJdbcUrl(),
                "--spring.datasource.username=" + postgres.getUsername(), "--spring.datasource.password=" + postgres.getPassword())) {
            assertFalse(context.containsBean("securityFilterChain"));
            id = context.getBean(AdminProvisioningService.class).provision(" ADMIN@EXAMPLE.CAT ", PASSWORD);
        }
        var admin = users.findById(id).orElseThrow();
        assertEquals(Role.ADMIN, admin.getRole());
        assertTrue(passwords.matches(PASSWORD, admin.getPasswordHash()));
        assertFalse(profiles.existsById(id));
        Browser browser = new Browser(port);
        var login = browser.post("/api/auth/login", Map.of("email", "admin@example.cat", "contrasenya", PASSWORD));
        assertEquals(200, login.statusCode(), login.body());
        assertEquals("admin", json.readTree(login.body()).get("tipus").asText());
        assertTrue(json.readTree(login.body()).get("universitatId").isNull());
        assertEquals(200, browser.get("/api/auth/me").statusCode());
        assertThrows(IllegalStateException.class, () -> provisioning.provision("another@example.cat", PASSWORD));
        assertEquals(1, users.count());
    }

    @Test
    void aNewServerInstanceRetainsAccountsButDoesNotInheritInMemorySessions() throws Exception {
        Browser original = new Browser(port);
        var registration = original.post("/api/auth/registre", registration("restart@example.cat"));
        String id = json.readTree(registration.body()).get("id").asText();
        String session = original.sessionId();
        var application = new SpringApplication(CampusVidaApplication.class);
        application.setLogStartupInfo(false);
        try (var next = (ServletWebServerApplicationContext) application.run(
                "--server.port=0", "--spring.datasource.url=" + postgres.getJdbcUrl(),
                "--spring.datasource.username=" + postgres.getUsername(), "--spring.datasource.password=" + postgres.getPassword())) {
            int nextPort = next.getWebServer().getPort();
            try (var client = HttpClient.newHttpClient()) {
                var oldSession = client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + nextPort + "/api/auth/me"))
                        .header("Cookie", "CDV_SESSION=" + session).GET().build(), HttpResponse.BodyHandlers.ofString());
                assertEquals(401, oldSession.statusCode());
            }
            var login = new Browser(nextPort).post("/api/auth/login", Map.of("email", "restart@example.cat", "contrasenya", PASSWORD));
            assertEquals(200, login.statusCode(), login.body());
            assertEquals(id, json.readTree(login.body()).get("id").asText());
        }
    }

    private static Map<String, Object> registration(String email) {
        var payload = new LinkedHashMap<String, Object>();
        payload.put("nom", " Anna ");
        payload.put("cognom", " Garcia ");
        payload.put("email", email);
        payload.put("contrasenya", PASSWORD);
        payload.put("universitatId", 4);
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

        String sessionId() {
            return cookies.getCookieStore().getCookies().stream().filter(c -> "CDV_SESSION".equals(c.getName()))
                    .map(HttpCookie::getValue).findFirst().orElseThrow();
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
    }
}
