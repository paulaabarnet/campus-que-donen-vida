package cat.campusvida.api.exception;

import cat.campusvida.application.exception.*;
import cat.campusvida.domain.exception.InvalidAccountException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(DuplicateEmailException.class)
    ResponseEntity<ApiErrorInformation> duplicate(DuplicateEmailException exception) {
        return error(409, exception.getMessage(), "correu-duplicat", "email");
    }

    @ExceptionHandler(UniversityNotFoundException.class)
    ResponseEntity<ApiErrorInformation> university(UniversityNotFoundException exception) {
        return error(422, exception.getMessage(), "validacio", "universitat");
    }

    @ExceptionHandler(InvalidDonationCodeException.class)
    ResponseEntity<ApiErrorInformation> wrongCode(InvalidDonationCodeException exception) {
        return error(422, exception.getMessage(), "codi-incorrecte", "codi");
    }

    @ExceptionHandler(DonationPointNotFoundException.class)
    ResponseEntity<ApiErrorInformation> point(DonationPointNotFoundException exception) {
        return error(422, exception.getMessage(), "validacio", "punt");
    }

    @ExceptionHandler(TooManyAttemptsException.class)
    ResponseEntity<ApiErrorInformation> tooMany(TooManyAttemptsException exception) {
        return error(429, exception.getMessage(), "massa-intents", "codi");
    }

    @ExceptionHandler(DonationTooSoonException.class)
    ResponseEntity<ApiErrorInformation> tooSoon(DonationTooSoonException exception) {
        return error(409, exception.getMessage(), "interval", null);
    }

    @ExceptionHandler(InvalidRequestException.class)
    ResponseEntity<ApiErrorInformation> invalidRequest(InvalidRequestException exception) {
        return error(422, exception.getMessage(), "validacio", exception.field());
    }

    @ExceptionHandler(NotFoundException.class)
    ResponseEntity<ApiErrorInformation> notFound(NotFoundException exception) {
        return error(404, exception.getMessage(), "no-trobat", null);
    }

    @ExceptionHandler(WrongPasswordException.class)
    ResponseEntity<ApiErrorInformation> wrongPassword(WrongPasswordException exception) {
        return error(422, exception.getMessage(), "credencials", "actual");
    }

    @ExceptionHandler(CampaignNotFoundException.class)
    ResponseEntity<ApiErrorInformation> campaign(CampaignNotFoundException exception) {
        return error(404, exception.getMessage(), "no-trobat", null);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ApiErrorInformation> badParameter(MethodArgumentTypeMismatchException exception) {
        return error(422, "El valor del camp «" + exception.getName() + "» no és vàlid.", "validacio", exception.getName());
    }

    @ExceptionHandler(InvalidAccountException.class)
    ResponseEntity<ApiErrorInformation> invalid(InvalidAccountException exception) {
        return error(422, exception.getMessage(), "validacio", exception.field());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiErrorInformation> validation(MethodArgumentNotValidException exception) {
        var first = exception.getBindingResult().getFieldErrors().getFirst();
        return error(422, first.getDefaultMessage(), "validacio", field(first.getField()));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<ApiErrorInformation> validation(ConstraintViolationException exception) {
        var first = exception.getConstraintViolations().iterator().next();
        String path = first.getPropertyPath().toString();
        return error(422, first.getMessage(), "validacio", field(path.substring(path.lastIndexOf('.') + 1)));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ApiErrorInformation> malformed() {
        return error(400, "El JSON no és vàlid o conté camps no admesos.", "peticio", null);
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ApiErrorInformation> credentials() {
        // Same response for unknown users, wrong passwords and disabled accounts.
        return error(401, "El correu o la contrasenya no són correctes.", "credencials", "contrasenya");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiErrorInformation> integrity() {
        return error(409, "No s'ha pogut desar el compte.", "conflicte", null);
    }

    private static String field(String field) {
        return switch (field) {
            case "universitatId" -> "universitat";
            case "puntId" -> "punt";
            case "dataInici" -> "inici";
            case "dataFi" -> "fi";
            case "multiplicador" -> "mult";
            default -> field;
        };
    }

    private static ResponseEntity<ApiErrorInformation> error(int status, String message, String code, String field) {
        return ResponseEntity.status(status).body(new ApiErrorInformation(message, code, field));
    }
}
