package cat.campusvida.application.outputDTO;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CampaignInformation(Long id, String nom, LocalDate dataInici, LocalDate dataFi,
                                  BigDecimal multiplicador, boolean activa, String descripcio) {
}
