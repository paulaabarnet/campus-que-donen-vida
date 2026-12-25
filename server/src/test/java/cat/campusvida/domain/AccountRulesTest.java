package cat.campusvida.domain;

import cat.campusvida.application.inputDTO.RegistrationCommand;
import cat.campusvida.configuration.PasswordConfiguration;
import cat.campusvida.domain.exception.InvalidAccountException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AccountRulesTest {
    @Test
    void emailIdentityIsNormalizedAndInvalidNamesAreRejected() {
        assertEquals("anna@example.cat", AccountRules.requireEmail(" ANNA@EXAMPLE.CAT "));
        assertThrows(InvalidAccountException.class, () -> AccountRules.requireEmail("a@b"));
        assertThrows(InvalidAccountException.class, () -> AccountRules.requireName(" ", "nom"));
    }

    @Test
    void passwordLimitCountsUtf8BytesWithoutTrimming() {
        assertTrue(AccountRules.validPassword("界".repeat(24)));
        assertFalse(AccountRules.validPassword("界".repeat(24) + "a"));
        assertFalse(AccountRules.validPassword("short"));
        assertFalse(AccountRules.validPassword(" ".repeat(10)));
        assertTrue(AccountRules.validPassword("  password  "));
    }

    @Test
    void publicRegistrationCannotChooseRoleAndCredentialsAreRedacted() {
        var command = new RegistrationCommand("Anna", "Garcia", "a@example.cat", "Secret123!", 4L);
        assertFalse(command.toString().contains("Secret123!"));
        var encoder = new PasswordConfiguration().passwordEncoder();
        var user = User.student(command.email(), encoder.encode(command.contrasenya()));
        assertEquals(Role.STUDENT, user.getRole());
        assertTrue(encoder.matches(command.contrasenya(), user.getPasswordHash()));
        assertNotEquals(command.contrasenya(), user.getPasswordHash());
    }
}
