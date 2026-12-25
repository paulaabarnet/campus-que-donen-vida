package cat.campusvida.persistence;

import cat.campusvida.domain.DonationPoint;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DonationPointRepository extends JpaRepository<DonationPoint, Long> {
    java.util.List<DonationPoint> findAllByOrderByIdAsc();
}
