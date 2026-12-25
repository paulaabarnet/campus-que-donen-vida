package cat.campusvida.application.exception;

public class TooManyAttemptsException extends RuntimeException {
    public TooManyAttemptsException() {
        super("Has fet massa intents. Torna-ho a provar d'aquí a uns minuts.");
    }
}
