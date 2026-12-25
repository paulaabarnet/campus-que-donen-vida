package cat.campusvida.application.exception;

public class WrongPasswordException extends RuntimeException {
    public WrongPasswordException() {
        super("La contrasenya actual no és correcta.");
    }
}
