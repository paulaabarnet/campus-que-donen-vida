package cat.campusvida.application.inputDTO;

import cat.campusvida.domain.AccountRules;
import jakarta.validation.constraints.*;

public record LoginCommand(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 72) String contrasenya) {
    public LoginCommand {
        email = AccountRules.normalizeEmail(email);
    }

    @Override
    public String toString() {
        return "LoginCommand[credentials redacted]";
    }
}
