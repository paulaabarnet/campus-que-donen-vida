package cat.campusvida.api;

import cat.campusvida.application.outputDTO.HealthInformation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    @GetMapping("/api/health")
    public HealthInformation health() {
        return new HealthInformation("UP");
    }
}
