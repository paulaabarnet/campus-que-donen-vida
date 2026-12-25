package cat.campusvida.domain;

import jakarta.persistence.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Role role;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected User() { }

    private User(String email, String passwordHash, Role role) {
        this.email = AccountRules.requireEmail(email);
        this.passwordHash = Objects.requireNonNull(passwordHash);
        if (!passwordHash.startsWith("{bcrypt}$2") || passwordHash.length() > 255) {
            throw new IllegalArgumentException("An encoded password is required");
        }
        this.role = Objects.requireNonNull(role);
        this.enabled = true;
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public static User student(String email, String passwordHash) {
        return new User(email, passwordHash, Role.STUDENT);
    }

    // Only the trusted provisioning service may call this factory.
    public static User administrator(String email, String passwordHash) {
        return new User(email, passwordHash, Role.ADMIN);
    }

    /** @param passwordHash an already encoded password (never a raw one). */
    public void changePassword(String passwordHash) {
        if (passwordHash == null || !passwordHash.startsWith("{bcrypt}$2") || passwordHash.length() > 255) {
            throw new IllegalArgumentException("An encoded password is required");
        }
        this.passwordHash = passwordHash;
    }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public boolean isEnabled() { return enabled; }
    public Instant getCreatedAt() { return createdAt; }
}
