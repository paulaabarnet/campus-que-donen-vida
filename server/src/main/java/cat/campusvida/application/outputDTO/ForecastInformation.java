package cat.campusvida.application.outputDTO;

/** What a donation made on a given date would do: score points or not, and under which campaign. */
public record ForecastInformation(boolean primera, DonationInformation.CampaignRef campanya) {
}
