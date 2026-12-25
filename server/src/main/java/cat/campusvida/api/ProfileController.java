package cat.campusvida.api;

import cat.campusvida.application.AccountManagementService;
import cat.campusvida.application.ProfileService;
import cat.campusvida.application.inputDTO.PasswordChangeCommand;
import cat.campusvida.application.inputDTO.ProfileUpdateCommand;
import cat.campusvida.application.outputDTO.AccountExport;
import cat.campusvida.application.outputDTO.ForecastInformation;
import cat.campusvida.application.outputDTO.ProfileInformation;
import cat.campusvida.application.outputDTO.UserInformation;
import cat.campusvida.configuration.security.SessionUser;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/me")
public class ProfileController {
    private final ProfileService service;
    private final AccountManagementService account;

    public ProfileController(ProfileService service, AccountManagementService account) {
        this.service = service;
        this.account = account;
    }

    @GetMapping
    public ProfileInformation profile(@AuthenticationPrincipal SessionUser principal) {
        return service.profile(principal.id());
    }

    @GetMapping("/previsio")
    public ForecastInformation forecast(@AuthenticationPrincipal SessionUser principal,
                                        @RequestParam(required = false) LocalDate data) {
        return service.forecast(principal.id(), data);
    }

    @PatchMapping
    public UserInformation update(@AuthenticationPrincipal SessionUser principal, @Valid @RequestBody ProfileUpdateCommand command) {
        return account.update(principal.id(), command);
    }

    @PostMapping("/contrasenya")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal SessionUser principal, @Valid @RequestBody PasswordChangeCommand command) {
        account.changePassword(principal.id(), command);
    }

    @GetMapping("/exportacio")
    public AccountExport export(@AuthenticationPrincipal SessionUser principal) {
        return account.export(principal.id());
    }

    /** Deletes the account and ends this session, the same way logout does. */
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal SessionUser principal, HttpServletRequest request, HttpServletResponse response) {
        account.delete(principal.id());
        var session = request.getSession(false);
        if (session != null) session.invalidate();
        SecurityContextHolder.clearContext();
        var cookie = new Cookie("CDV_SESSION", "");
        cookie.setPath("/");
        cookie.setMaxAge(0);
        cookie.setHttpOnly(true);
        response.addCookie(cookie);
    }
}
