package cat.campusvida.api;

import cat.campusvida.application.AccountService;
import cat.campusvida.application.RegistrationService;
import cat.campusvida.application.inputDTO.LoginCommand;
import cat.campusvida.application.inputDTO.RecoveryCommand;
import cat.campusvida.application.inputDTO.ResetCommand;
import cat.campusvida.application.PasswordRecoveryService;
import cat.campusvida.application.inputDTO.RegistrationCommand;
import cat.campusvida.application.outputDTO.UserInformation;
import cat.campusvida.configuration.security.AuthenticationSessionService;
import cat.campusvida.configuration.security.SessionUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final RegistrationService registration;
    private final AccountService accounts;
    private final AuthenticationManager authenticationManager;
    private final AuthenticationSessionService sessions;
    private final PasswordRecoveryService recovery;

    public AuthController(RegistrationService registration, AccountService accounts,
                          AuthenticationManager authenticationManager, AuthenticationSessionService sessions,
                          PasswordRecoveryService recovery) {
        this.registration = registration;
        this.accounts = accounts;
        this.authenticationManager = authenticationManager;
        this.sessions = sessions;
        this.recovery = recovery;
    }

    @PostMapping("/registre")
    public ResponseEntity<UserInformation> register(@Valid @RequestBody RegistrationCommand command,
                                                   HttpServletRequest request, HttpServletResponse response) {
        UserInformation user = registration.register(command);
        // The transactional service has committed before a session is established.
        sessions.start(user.id(), List.of(new SimpleGrantedAuthority("ROLE_STUDENT")), request, response);
        return ResponseEntity.created(URI.create("/api/auth/me")).body(user);
    }

    @PostMapping("/login")
    public UserInformation login(@Valid @RequestBody LoginCommand command,
                                 HttpServletRequest request, HttpServletResponse response) {
        if (command.contrasenya().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadCredentialsException("Invalid credentials");
        }
        var authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(command.email(), command.contrasenya()));
        UUID userId = UUID.fromString(authentication.getName());
        UserInformation user = accounts.current(userId);
        sessions.start(userId, authentication.getAuthorities(), request, response);
        return user;
    }

    /** Always answers 202, whether or not the account exists, so it cannot reveal which emails are registered. */
    @PostMapping("/recuperar")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void recover(@Valid @RequestBody RecoveryCommand command) {
        recovery.requestReset(command.email());
    }

    @PostMapping("/restablir")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@Valid @RequestBody ResetCommand command) {
        recovery.reset(command.token(), command.contrasenya());
    }

    @GetMapping("/me")
    public UserInformation me(@AuthenticationPrincipal SessionUser principal) {
        return accounts.current(principal.id());
    }

    @GetMapping("/csrf")
    public CsrfInformation csrf(CsrfToken token) {
        return new CsrfInformation(token.getToken(), token.getHeaderName(), token.getParameterName());
    }

    public record CsrfInformation(String token, String headerName, String parameterName) { }
}
