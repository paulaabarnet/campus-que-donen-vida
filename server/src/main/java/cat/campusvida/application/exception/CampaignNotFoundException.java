package cat.campusvida.application.exception;

public class CampaignNotFoundException extends RuntimeException {
    public CampaignNotFoundException() {
        super("Campanya no trobada.");
    }
}
