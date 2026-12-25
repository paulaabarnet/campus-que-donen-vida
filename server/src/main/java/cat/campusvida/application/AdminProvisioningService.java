package cat.campusvida.application;

import cat.campusvida.application.exception.DuplicateEmailException;
import cat.campusvida.domain.AccountRules;
import cat.campusvida.domain.Role;
import cat.campusvida.domain.User;
import cat.campusvida.domain.exception.InvalidAccountException;
import cat.campusvida.persistence.UserRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AdminProvisioningService {
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JdbcTemplate jdbc;

    public AdminProvisioningService(UserRepository users, PasswordEncoder passwords, JdbcTemplate jdbc) {
        this.users = users;
        this.passwords = passwords;
        this.jdbc = jdbc;
    }

    @Transactional
    public UUID provision(String email, CharSequence rawPassword) {
        String normalized = AccountRules.requireEmail(email);
        if (!AccountRules.validPassword(rawPassword)) {
            throw new InvalidAccountException("Contrasenya no vàlida.", "contrasenya");
        }
        // Serializes first-administrator provisioning across processes using this database only.
        jdbc.execute("SELECT pg_advisory_xact_lock(40626, 1)");
        if (users.existsByRole(Role.ADMIN)) {
            throw new IllegalStateException("The initial administrator has already been provisioned");
        }
        if (users.existsByEmail(normalized)) throw new DuplicateEmailException();
        return users.saveAndFlush(User.administrator(normalized, passwords.encode(rawPassword))).getId();
    }
}
