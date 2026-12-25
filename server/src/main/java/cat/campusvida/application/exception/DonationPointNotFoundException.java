package cat.campusvida.application.exception;

public class DonationPointNotFoundException extends RuntimeException {
    public DonationPointNotFoundException() {
        super("Selecciona un punt de donació vàlid.");
    }
}
