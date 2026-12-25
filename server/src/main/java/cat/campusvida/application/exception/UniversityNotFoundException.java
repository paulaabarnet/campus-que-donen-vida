package cat.campusvida.application.exception;

public class UniversityNotFoundException extends RuntimeException {
    public UniversityNotFoundException() {
        super("Selecciona una universitat vàlida.");
    }
}
