package cat.campusvida.application.inputDTO;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CampaignCommand(
        @NotBlank(message = "Escriu el nom de la campanya.")
        @Size(max = 200, message = "El nom no pot superar els 200 caràcters.") String nom,
        @NotNull(message = "Indica la data d'inici.") LocalDate dataInici,
        @NotNull(message = "Indica la data de fi.") LocalDate dataFi,
        @NotNull(message = "El multiplicador ha de ser entre 1 i 5.")
        @DecimalMin(value = "1", message = "El multiplicador ha de ser entre 1 i 5.")
        @DecimalMax(value = "5", message = "El multiplicador ha de ser entre 1 i 5.") BigDecimal multiplicador,
        @Size(max = 500, message = "La descripció no pot superar els 500 caràcters.") String descripcio) {
    public CampaignCommand {
        nom = nom == null ? null : nom.strip();
        descripcio = descripcio == null ? "" : descripcio.strip();
    }
}
