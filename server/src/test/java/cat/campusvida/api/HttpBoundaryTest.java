package cat.campusvida.api;

import cat.campusvida.configuration.SecurityConfiguration;
import cat.campusvida.configuration.PasswordConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.core.userdetails.UserDetailsService;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(HealthController.class)
@Import({SecurityConfiguration.class, PasswordConfiguration.class})
class HttpBoundaryTest {

    @MockitoBean
    UserDetailsService users;

    @Autowired
    MockMvc mvc;

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void existingFrontendIsServedWithoutAnEmbeddedCopy() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().bytes(Files.readAllBytes(Path.of("../web/index.html"))));
        mvc.perform(get("/js/config.js"))
                .andExpect(status().isOk())
                .andExpect(content().bytes(Files.readAllBytes(Path.of("../web/js/config.js"))));
    }

    @Test
    void businessApiDoesNotExposeAnonymousData() throws Exception {
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codi").value("no-autenticat"));
    }

    @Test
    void demoDataSwitchDoesNotExistOutsideTheDemoProfile() throws Exception {
        mvc.perform(get("/api/demo")).andExpect(status().isNotFound());
        mvc.perform(get("/api/demo/codi/3")).andExpect(status().isNotFound());
    }

    @Test
    void writesRequireCsrfProtection() throws Exception {
        mvc.perform(post("/api/auth/login"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codi").value("prohibit"));
    }

    @Test
    void csrfTokenAloneDoesNotAuthenticateARequest() throws Exception {
        mvc.perform(post("/api/private").with(csrf()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codi").value("no-autenticat"));
    }

    @Test
    void donationsRequireAuthentication() throws Exception {
        mvc.perform(post("/api/donacions").with(csrf()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codi").value("no-autenticat"));
    }
}
