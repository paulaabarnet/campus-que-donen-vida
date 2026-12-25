package cat.campusvida.persistence;

import cat.campusvida.domain.Campaign;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface CampaignRepository extends JpaRepository<Campaign, Long> {
    List<Campaign> findAllByOrderByStartsOnAscIdAsc();

    @Query("select c from Campaign c where c.active = true and c.startsOn <= :date and c.endsOn >= :date "
            + "order by c.multiplier desc, c.id asc")
    List<Campaign> findActiveOn(@Param("date") LocalDate date);
}
