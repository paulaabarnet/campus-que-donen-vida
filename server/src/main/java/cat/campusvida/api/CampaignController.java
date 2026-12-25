package cat.campusvida.api;

import cat.campusvida.application.CampaignService;
import cat.campusvida.application.inputDTO.CampaignCommand;
import cat.campusvida.application.inputDTO.CampaignStatusCommand;
import cat.campusvida.application.outputDTO.CampaignInformation;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class CampaignController {
    private final CampaignService service;

    public CampaignController(CampaignService service) {
        this.service = service;
    }

    @GetMapping("/api/campanyes")
    public List<CampaignInformation> list() {
        return service.list();
    }

    @PostMapping("/api/campanyes")
    @ResponseStatus(HttpStatus.CREATED)
    public CampaignInformation create(@Valid @RequestBody CampaignCommand command) {
        return service.create(command);
    }

    @PatchMapping("/api/campanyes/{id}")
    public CampaignInformation setActive(@PathVariable Long id, @Valid @RequestBody CampaignStatusCommand command) {
        return service.setActive(id, command.activa());
    }
}
