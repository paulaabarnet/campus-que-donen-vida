package cat.campusvida.application.outputDTO;

import java.time.Instant;
import java.util.UUID;

public record UserInformation(UUID id, String nom, String cognom, String email,
                              String tipus, Long universitatId, Instant dataRegistre) {
}
