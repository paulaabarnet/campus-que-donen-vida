package cat.campusvida.application.outputDTO;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Copy of everything the platform stores about the requesting donor (right of access / portability). */
public record AccountExport(Instant exportatEl, UserInformation persona, UniversityInformation universitat,
                            List<ExportedDonation> donacions) {
    public record ExportedDonation(LocalDate data, boolean validada, BigDecimal litres, BigDecimal punts,
                                   String punt, String campanya) { }
}
