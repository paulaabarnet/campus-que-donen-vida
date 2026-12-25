package cat.campusvida.application.outputDTO;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record PeoplePage(long total, int pagina, int mida, List<Person> items) {
    public record Person(UUID id, String nom, String cognom, String email, Long universitatId, Instant dataRegistre,
                         String universitatSigla, String universitatNom, long donacions, LocalDate ultimaDonacio) { }
}
