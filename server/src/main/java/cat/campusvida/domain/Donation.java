package cat.campusvida.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(name = "donations")
public class Donation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private StudentProfile student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "point_id", nullable = false)
    private DonationPoint point;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "campaign_id")
    private Campaign campaign;

    @Column(name = "donated_on", nullable = false)
    private LocalDate donatedOn;

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal liters;

    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal points;

    @Column(nullable = false)
    private boolean validated;

    @Column(name = "validated_at")
    private Instant validatedAt;

    protected Donation() { }

    public Donation(StudentProfile student, DonationPoint point, Campaign campaign, LocalDate donatedOn,
                    BigDecimal liters, BigDecimal points, Instant validatedAt) {
        this.student = Objects.requireNonNull(student);
        this.point = Objects.requireNonNull(point);
        this.campaign = campaign;
        this.donatedOn = Objects.requireNonNull(donatedOn);
        this.liters = Objects.requireNonNull(liters);
        this.points = Objects.requireNonNull(points);
        this.validated = true;
        this.validatedAt = Objects.requireNonNull(validatedAt);
    }

    /** Recomputes the points after another donation of the same course is withdrawn (only the first one scores). */
    public void rescore(BigDecimal points) { this.points = Objects.requireNonNull(points); }

    public Long getId() { return id; }
    public StudentProfile getStudent() { return student; }
    public LocalDate getDonatedOn() { return donatedOn; }
    public BigDecimal getLiters() { return liters; }
    public BigDecimal getPoints() { return points; }
    public boolean isValidated() { return validated; }
    public DonationPoint getPoint() { return point; }
    public Campaign getCampaign() { return campaign; }
}
