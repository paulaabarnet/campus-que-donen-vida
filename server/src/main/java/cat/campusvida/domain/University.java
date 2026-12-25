package cat.campusvida.domain;

import jakarta.persistence.*;

import java.util.Objects;

@Entity
@Table(name = "universities")
public class University {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, unique = true, length = 16)
    private String abbreviation;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(name = "student_count", nullable = false)
    private int studentCount;

    @Column(name = "student_count_estimated", nullable = false)
    private boolean studentCountEstimated;

    protected University() { }

    /** A university entered by staff; its student count is an official figure, not an estimate. */
    public University(String name, String abbreviation, String city, int studentCount) {
        update(name, abbreviation, city, studentCount);
    }

    public void update(String name, String abbreviation, String city, int studentCount) {
        if (studentCount <= 0) throw new IllegalArgumentException("A university needs students");
        this.name = Objects.requireNonNull(name);
        this.abbreviation = Objects.requireNonNull(abbreviation);
        this.city = city == null ? "" : city;
        this.studentCount = studentCount;
        this.studentCountEstimated = false;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getAbbreviation() { return abbreviation; }
    public String getCity() { return city; }
    public int getStudentCount() { return studentCount; }
    public boolean isStudentCountEstimated() { return studentCountEstimated; }
}
