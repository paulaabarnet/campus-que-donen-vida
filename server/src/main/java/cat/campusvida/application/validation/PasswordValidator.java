package cat.campusvida.application.validation;

import cat.campusvida.domain.AccountRules;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class PasswordValidator implements ConstraintValidator<ValidPassword, String> {
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        return AccountRules.validPassword(value);
    }
}
