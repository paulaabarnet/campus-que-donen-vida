package cat.campusvida.domain;

import cat.campusvida.domain.exception.InvalidAccountException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

public final class AccountRules {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private AccountRules() { }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }

    public static String requireEmail(String email) {
        String normalized = normalizeEmail(email);
        if (normalized == null || normalized.length() > 254 || !EMAIL.matcher(normalized).matches()) {
            throw new InvalidAccountException("Escriu un correu electrònic vàlid.", "email");
        }
        return normalized;
    }

    public static String requireName(String value, String field) {
        if (value == null || value.isBlank() || value.strip().length() > 100) {
            throw new InvalidAccountException("El nom i els cognoms han de tenir entre 1 i 100 caràcters.", field);
        }
        return value.strip();
    }

    public static boolean validPassword(CharSequence value) {
        if (value == null) return false;
        String password = value.toString();
        return !password.isBlank()
                && password.codePointCount(0, password.length()) >= 8
                && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
