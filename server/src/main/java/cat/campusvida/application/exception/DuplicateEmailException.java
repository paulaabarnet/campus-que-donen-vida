package cat.campusvida.application.exception;

public class DuplicateEmailException extends RuntimeException {
    public DuplicateEmailException() {
        super("Ja existeix un compte amb aquest correu.");
    }
}
