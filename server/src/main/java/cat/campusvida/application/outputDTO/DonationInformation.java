package cat.campusvida.application.outputDTO;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DonationInformation(Long id, LocalDate data, BigDecimal litres, BigDecimal puntsGenerats,
                                  boolean validada, PointRef punt, CampaignRef campanya) {
    public record PointRef(Long id, String nom) { }

    public record CampaignRef(Long id, String nom, BigDecimal multiplicador) { }
}
