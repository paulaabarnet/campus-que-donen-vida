package cat.campusvida.application.outputDTO;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Everything the donor's profile page shows. Contains only the caller's own data. */
public record ProfileInformation(UserInformation usuari, UniversityInformation universitat,
                                 List<ProfileDonation> donacions, RankingRow classificacio, String curs) {
    public record ProfileDonation(Long id, LocalDate data, BigDecimal litres, BigDecimal puntsGenerats,
                                  boolean validada, DonationPointInformation punt, CampaignInformation campanya) { }
}
