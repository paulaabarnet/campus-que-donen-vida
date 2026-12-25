package cat.campusvida.application.inputDTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** {@code id} is accepted because the web form sends it, but the URL is what identifies the university. */
public record UniversityCommand(
        Long id,
        @NotBlank(message = "Escriu el nom de la universitat.") @Size(max = 200, message = "El nom no pot superar els 200 caràcters.") String nom,
        @NotBlank(message = "Escriu la sigla.") @Size(max = 16, message = "La sigla no pot superar els 16 caràcters.") String sigla,
        @Size(max = 100, message = "La ciutat no pot superar els 100 caràcters.") String ciutat,
        @NotNull(message = "El nombre d'estudiants ha de ser més gran que zero.")
        @Positive(message = "El nombre d'estudiants ha de ser més gran que zero.") Integer numEstudiants) {
    public UniversityCommand {
        nom = nom == null ? null : nom.strip();
        sigla = sigla == null ? null : sigla.strip();
        ciutat = ciutat == null ? "" : ciutat.strip();
    }
}
