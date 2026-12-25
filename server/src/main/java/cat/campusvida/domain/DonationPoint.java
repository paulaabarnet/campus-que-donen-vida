package cat.campusvida.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "donation_points")
public class DonationPoint {
    @Id
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;
    @Column(nullable = false, length = 32)
    private String kind;
    @Column(nullable = false, length = 300)
    private String address;
    @Column(nullable = false, length = 200)
    private String schedule;

    // Never exposed through any DTO.
    @Column(nullable = false, length = 128)
    private String secret;

    protected DonationPoint() { }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getKind() { return kind; }
    public String getAddress() { return address; }
    public String getSchedule() { return schedule; }
    public String getSecret() { return secret; }
}
