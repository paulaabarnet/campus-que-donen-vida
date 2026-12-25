package cat.campusvida.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(name = "campaigns")
public class Campaign {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;

    @Column(name = "ends_on", nullable = false)
    private LocalDate endsOn;

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal multiplier;

    @Column(nullable = false)
    private boolean active;

    @Column(nullable = false, length = 500)
    private String description;

    protected Campaign() { }

    public Campaign(String name, LocalDate startsOn, LocalDate endsOn, BigDecimal multiplier, String description) {
        this.name = Objects.requireNonNull(name);
        this.startsOn = Objects.requireNonNull(startsOn);
        this.endsOn = Objects.requireNonNull(endsOn);
        this.multiplier = Objects.requireNonNull(multiplier);
        this.description = description == null ? "" : description;
        this.active = true;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public LocalDate getStartsOn() { return startsOn; }
    public LocalDate getEndsOn() { return endsOn; }
    public BigDecimal getMultiplier() { return multiplier; }
    public boolean isActive() { return active; }
    public String getDescription() { return description; }
    public void setActive(boolean active) { this.active = active; }
}
