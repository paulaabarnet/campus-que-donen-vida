package cat.campusvida.domain.exception;

public class InvalidAccountException extends RuntimeException {
    private final String field;

    public InvalidAccountException(String message, String field) {
        super(message);
        this.field = field;
    }

    public String field() {
        return field;
    }
}
