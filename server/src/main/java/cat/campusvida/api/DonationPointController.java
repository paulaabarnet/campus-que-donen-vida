package cat.campusvida.api;

import cat.campusvida.application.DonationPointService;
import cat.campusvida.application.outputDTO.DonationPointInformation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class DonationPointController {
    private final DonationPointService service;

    public DonationPointController(DonationPointService service) {
        this.service = service;
    }

    @GetMapping("/api/punts")
    public List<DonationPointInformation> points() {
        return service.list();
    }
}
