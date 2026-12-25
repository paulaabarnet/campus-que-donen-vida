package cat.campusvida.configuration;

import cat.campusvida.api.exception.ApiErrorInformation;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.*;
import org.springframework.security.web.csrf.*;
import org.springframework.security.web.authentication.session.*;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class SecurityConfiguration {
    /** Data the public pages need before anyone signs in. */
    private static final String[] PUBLIC_READS = {"/api/health", "/api/auth/csrf", "/api/universitats", "/api/punts",
            "/api/campanyes", "/api/classificacio", "/api/estadistiques/generals", "/api/guanyadores", "/api/demo", "/api/demo/codi/*"};

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService users, PasswordEncoder passwords) {
        var provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(passwords);
        return new ProviderManager(provider);
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new DelegatingSecurityContextRepository(
                new RequestAttributeSecurityContextRepository(), new HttpSessionSecurityContextRepository());
    }

    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        return new HttpSessionCsrfTokenRepository();
    }

    @Bean
    SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrf) {
        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(), new CsrfAuthenticationStrategy(csrf)));
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityContextRepository contexts,
                                           CsrfTokenRepository csrf, JsonMapper json) throws Exception {
        return http
                .authorizeHttpRequests(authorize -> authorize
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_READS).permitAll()
                        .requestMatchers(HttpMethod.HEAD, PUBLIC_READS).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/registre", "/api/auth/login", "/api/auth/recuperar", "/api/auth/restablir").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/me", "/api/me/previsio", "/api/me/exportacio").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.PATCH, "/api/me").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.DELETE, "/api/me").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.POST, "/api/me/contrasenya").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/api/estudiants", "/api/estudiants/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/universitats").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/universitats/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/estadistiques").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/campanyes").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/campanyes/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/auth/me").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/donacions").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.DELETE, "/api/donacions/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET,
                                "/", "/*.html", "/css/**", "/js/**", "/img/**").permitAll()
                        .requestMatchers(HttpMethod.HEAD,
                                "/", "/*.html", "/css/**", "/js/**", "/img/**").permitAll()
                        .anyRequest().denyAll())
                .securityContext(context -> context.securityContextRepository(contexts).requireExplicitSave(true))
                .csrf(config -> config.csrfTokenRepository(csrf))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(logout -> logout.logoutUrl("/api/auth/logout")
                        .deleteCookies("CDV_SESSION")
                        .logoutSuccessHandler((request, response, auth) -> response.setStatus(204)))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, exception) -> writeError(json, response, 401,
                                new ApiErrorInformation("Cal iniciar sessió.", "no-autenticat", null)))
                        .accessDeniedHandler((request, response, exception) -> writeError(json, response, 403,
                                new ApiErrorInformation("Operació no permesa o token CSRF no vàlid.", "prohibit", null))))
                .build();
    }

    private static void writeError(JsonMapper json, HttpServletResponse response, int status,
                                   ApiErrorInformation error) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(json.writeValueAsString(error));
    }
}
