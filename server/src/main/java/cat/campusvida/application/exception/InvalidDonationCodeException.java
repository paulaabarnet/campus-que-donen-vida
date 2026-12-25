package cat.campusvida.application.exception;

public class InvalidDonationCodeException extends RuntimeException {
    public InvalidDonationCodeException() {
        super("El codi no és correcte o ha caducat.");
    }
}
