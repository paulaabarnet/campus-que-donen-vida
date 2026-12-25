package cat.campusvida.application;

import cat.campusvida.application.outputDTO.DonationPointInformation;
import cat.campusvida.persistence.DonationPointRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DonationPointService {
    private final DonationPointRepository points;

    public DonationPointService(DonationPointRepository points) {
        this.points = points;
    }

    @Transactional(readOnly = true)
    public List<DonationPointInformation> list() {
        return points.findAllByOrderByIdAsc().stream()
                .map(p -> new DonationPointInformation(p.getId(), p.getName(), p.getKind(), p.getAddress(), p.getSchedule()))
                .toList();
    }
}
