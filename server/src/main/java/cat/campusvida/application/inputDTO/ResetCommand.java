package cat.campusvida.application.inputDTO;

import cat.campusvida.application.validation.ValidPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetCommand(
        @NotBlank(message = "L'enllaç no és vàlid o ha caducat. Demana'n un de nou.")
        @Size(max = 100, message = "L'enllaç no és vàlid o ha caducat. Demana'n un de nou.") String token,
        @ValidPassword String contrasenya) {
    @Override
    public String toString() {
        return "ResetCommand[redacted]";
    }
}
