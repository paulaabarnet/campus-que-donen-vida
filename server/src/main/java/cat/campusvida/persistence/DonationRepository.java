package cat.campusvida.persistence;

import cat.campusvida.domain.Donation;
import cat.campusvida.domain.StudentProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface DonationRepository extends JpaRepository<Donation, Long> {
    Optional<Donation> findFirstByStudentOrderByDonatedOnDesc(StudentProfile student);

    @org.springframework.data.jpa.repository.Query("select d from Donation d join fetch d.point left join fetch d.campaign "
            + "where d.student = :student order by d.donatedOn desc, d.id desc")
    java.util.List<Donation> findProfileDonations(@org.springframework.data.repository.query.Param("student") StudentProfile student);

    boolean existsByStudentAndDonatedOnBetween(StudentProfile student, LocalDate from, LocalDate to);

    @org.springframework.data.jpa.repository.Query("select d from Donation d left join fetch d.campaign "
            + "where d.student = :student and d.donatedOn between :from and :to order by d.donatedOn asc, d.id asc")
    java.util.List<Donation> findCourseDonations(@org.springframework.data.repository.query.Param("student") StudentProfile student,
                                                 @org.springframework.data.repository.query.Param("from") LocalDate from,
                                                 @org.springframework.data.repository.query.Param("to") LocalDate to);
}
