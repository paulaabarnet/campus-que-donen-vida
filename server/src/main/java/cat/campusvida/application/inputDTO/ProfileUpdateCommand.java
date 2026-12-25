package cat.campusvida.application.inputDTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ProfileUpdateCommand(
        @NotBlank(message = "Escriu el teu nom.") @Size(max = 100, message = "El nom no pot superar els 100 caràcters.") String nom,
        @NotBlank(message = "Escriu els teus cognoms.") @Size(max = 100, message = "Els cognoms no poden superar els 100 caràcters.") String cognom,
        @NotNull(message = "Selecciona la universitat.") @Positive(message = "Selecciona una universitat vàlida.") Long universitatId) {
    public ProfileUpdateCommand {
        nom = nom == null ? null : nom.strip();
        cognom = cognom == null ? null : cognom.strip();
    }
}
