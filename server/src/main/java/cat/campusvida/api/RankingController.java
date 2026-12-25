package cat.campusvida.api;

import cat.campusvida.application.RankingService;
import cat.campusvida.application.outputDTO.AdminStatistics;
import cat.campusvida.application.outputDTO.GeneralStatistics;
import cat.campusvida.application.outputDTO.RankingInformation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RankingController {
    private final RankingService service;

    public RankingController(RankingService service) {
        this.service = service;
    }

    @GetMapping("/api/classificacio")
    public RankingInformation ranking(@RequestParam(required = false) String curs) {
        return service.ranking(curs);
    }

    @GetMapping("/api/estadistiques/generals")
    public GeneralStatistics general() {
        return service.general();
    }

    @GetMapping("/api/guanyadores")
    public java.util.List<cat.campusvida.application.outputDTO.WinnerInformation> winners() {
        return service.winners();
    }

    @GetMapping("/api/estadistiques")
    public AdminStatistics administration() {
        return service.administration();
    }
}
