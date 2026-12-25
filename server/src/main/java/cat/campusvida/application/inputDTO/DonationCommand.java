package cat.campusvida.application.inputDTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record DonationCommand(
        @NotNull(message = "Selecciona on has donat.") @Positive(message = "Selecciona on has donat.") Long puntId,
        @NotBlank(message = "Escriu el codi del punt.")
        @Pattern(regexp = "\\d{6}", message = "El codi té 6 xifres.") String codi) {
    public DonationCommand {
        codi = codi == null ? null : codi.strip();
    }
}
