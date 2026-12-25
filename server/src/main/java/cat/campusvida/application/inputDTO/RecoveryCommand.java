package cat.campusvida.application.inputDTO;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RecoveryCommand(
        @NotBlank(message = "Escriu el teu correu electrònic.")
        @Email(message = "El correu no sembla vàlid.")
        @Size(max = 254, message = "El correu no pot superar els 254 caràcters.") String email) {
    public RecoveryCommand {
        email = cat.campusvida.domain.AccountRules.normalizeEmail(email);
    }

    @Override
    public String toString() {
        return "RecoveryCommand[redacted]";
    }
}
