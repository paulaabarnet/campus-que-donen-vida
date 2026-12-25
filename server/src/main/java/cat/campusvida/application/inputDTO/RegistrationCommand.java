package cat.campusvida.application.inputDTO;

import cat.campusvida.application.validation.ValidPassword;
import cat.campusvida.domain.AccountRules;
import jakarta.validation.constraints.*;

public record RegistrationCommand(
        @NotBlank(message = "Escriu el teu nom.") @Size(max = 100, message = "El nom no pot superar els 100 caràcters.") String nom,
        @NotBlank(message = "Escriu els teus cognoms.") @Size(max = 100, message = "Els cognoms no poden superar els 100 caràcters.") String cognom,
        @NotBlank(message = "Escriu el teu correu.") @Email(message = "Escriu un correu electrònic vàlid.")
        @Size(max = 254, message = "El correu no pot superar els 254 caràcters.") String email,
        @ValidPassword String contrasenya,
        @NotNull(message = "Selecciona la universitat.") @Positive(message = "Selecciona una universitat vàlida.") Long universitatId) {

    public RegistrationCommand {
        nom = nom == null ? null : nom.strip();
        cognom = cognom == null ? null : cognom.strip();
        email = AccountRules.normalizeEmail(email);
    }

    @Override
    public String toString() {
        return "RegistrationCommand[credentials redacted]";
    }
}
