package cat.campusvida.application.inputDTO;

import cat.campusvida.application.validation.ValidPassword;
import jakarta.validation.constraints.NotBlank;

public record PasswordChangeCommand(
        @NotBlank(message = "Escriu la contrasenya actual.") String actual,
        @ValidPassword String nova) {
    @Override
    public String toString() {
        return "PasswordChangeCommand[redacted]";
    }
}
