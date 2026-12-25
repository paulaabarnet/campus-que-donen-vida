package cat.campusvida.application;

import cat.campusvida.application.exception.InvalidRequestException;
import cat.campusvida.domain.AccountRules;
import cat.campusvida.domain.User;
import cat.campusvida.persistence.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Single-use, 30-minute password reset links sent by mail. Only a SHA-256 hash of each token is stored, the token
 * travels in the URL fragment (never sent to servers or logged by proxies), and the caller always gets the same
 * answer whether or not the address belongs to an account.
 */
@Service
public class PasswordRecoveryService {
    static final Duration VALIDITY = Duration.ofMinutes(30);
    /** At most one mail per account in this window, so nobody can flood someone else's inbox. */
    static final Duration RESEND_INTERVAL = Duration.ofMinutes(1);
    private static final String INVALID = "L'enllaç no és vàlid o ha caducat. Demana'n un de nou.";
    private static final Logger LOG = LoggerFactory.getLogger(PasswordRecoveryService.class);

    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final JavaMailSender mail;
    private final Clock clock;
    private final String publicUrl;
    private final String from;
    private final SecureRandom random = new SecureRandom();

    public PasswordRecoveryService(JdbcTemplate jdbc, UserRepository users, PasswordEncoder passwords, JavaMailSender mail,
                                   Clock clock, @Value("${cdv.public-url}") String publicUrl,
                                   @Value("${cdv.mail.from}") String from) {
        this.jdbc = jdbc;
        this.users = users;
        this.passwords = passwords;
        this.mail = mail;
        this.clock = clock;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
        this.from = from;
    }

    @Transactional
    public void requestReset(String email) {
        var user = users.findByEmail(AccountRules.normalizeEmail(email)).filter(User::isEnabled).orElse(null);
        if (user == null) return;
        Instant now = clock.instant();
        Boolean recent = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM password_reset_tokens WHERE user_id = ? AND created_at > ?)",
                Boolean.class, user.getId(), utc(now.minus(RESEND_INTERVAL)));
        if (Boolean.TRUE.equals(recent)) return;

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        // A new link replaces any previous one.
        jdbc.update("DELETE FROM password_reset_tokens WHERE user_id = ?", user.getId());
        jdbc.update("INSERT INTO password_reset_tokens (user_id, token_hash, expires_at, created_at) VALUES (?, ?, ?, ?)",
                user.getId(), hash(token), utc(now.plus(VALIDITY)), utc(now));

        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(user.getEmail());
        message.setSubject("Restableix la contrasenya · Campus que donen vida");
        message.setText("""
                Hola,

                Hem rebut una petició per restablir la contrasenya del teu compte a Campus que donen vida.
                Obre aquest enllaç en els propers 30 minuts per triar-ne una de nova:

                %s/restablir.html#token=%s

                Si no ho has demanat tu, ignora aquest missatge: la teva contrasenya no canviarà.
                """.formatted(publicUrl, token));
        try {
            mail.send(message);
        } catch (MailException e) {
            // The caller must not learn whether the account exists, so the failure is only logged (without the address).
            LOG.error("Password recovery mail could not be sent: {}", e.getClass().getSimpleName());
        }
    }

    @Transactional
    public void reset(String token, String rawPassword) {
        Instant now = clock.instant();
        var owners = jdbc.query("UPDATE password_reset_tokens SET used_at = ? "
                        + "WHERE token_hash = ? AND used_at IS NULL AND expires_at > ? RETURNING user_id",
                (rs, i) -> rs.getObject(1, UUID.class), utc(now), hash(token), utc(now));
        if (owners.isEmpty()) throw new InvalidRequestException(INVALID, "token");
        var user = users.findById(owners.getFirst()).filter(User::isEnabled)
                .orElseThrow(() -> new InvalidRequestException(INVALID, "token"));
        user.changePassword(passwords.encode(rawPassword));
        jdbc.update("DELETE FROM password_reset_tokens WHERE user_id = ? AND used_at IS NULL", user.getId());
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
