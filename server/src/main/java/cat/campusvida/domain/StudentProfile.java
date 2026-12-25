package cat.campusvida.domain;

import jakarta.persistence.*;

import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "student_profiles")
public class StudentProfile {
    @Id
    @Column(name = "user_id")
    private UUID id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "university_id", nullable = false)
    private University university;

    protected StudentProfile() { }

    public StudentProfile(User user, String firstName, String lastName, University university) {
        this.user = Objects.requireNonNull(user);
        if (user.getRole() != Role.STUDENT) {
            throw new IllegalArgumentException("Only students have a student profile");
        }
        this.firstName = AccountRules.requireName(firstName, "nom");
        this.lastName = AccountRules.requireName(lastName, "cognom");
        this.university = Objects.requireNonNull(university);
    }

    public UUID getId() { return id; }
    public User getUser() { return user; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public University getUniversity() { return university; }

    public void rename(String firstName, String lastName) {
        this.firstName = AccountRules.requireName(firstName, "nom");
        this.lastName = AccountRules.requireName(lastName, "cognom");
    }

    /** Callers must check first that no validated donation already counts for the current university. */
    public void moveTo(University university) {
        this.university = Objects.requireNonNull(university);
    }
}
