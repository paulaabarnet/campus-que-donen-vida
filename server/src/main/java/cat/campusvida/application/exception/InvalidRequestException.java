package cat.campusvida.application.exception;

/** A well-formed request whose values break a rule; {@code field} names the form field to highlight. */
public class InvalidRequestException extends RuntimeException {
    private final String field;

    public InvalidRequestException(String message, String field) {
        super(message);
        this.field = field;
    }

    public String field() {
        return field;
    }
}
