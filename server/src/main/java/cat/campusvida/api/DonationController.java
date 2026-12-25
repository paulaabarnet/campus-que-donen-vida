package cat.campusvida.api;

import cat.campusvida.application.DonationService;
import cat.campusvida.application.inputDTO.DonationCommand;
import cat.campusvida.application.outputDTO.DonationInformation;
import cat.campusvida.configuration.security.SessionUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
public class DonationController {
    private final DonationService service;

    public DonationController(DonationService service) {
        this.service = service;
    }

    @PostMapping("/api/donacions")
    @ResponseStatus(HttpStatus.CREATED)
    public DonationInformation register(@AuthenticationPrincipal SessionUser principal,
                                        @Valid @RequestBody DonationCommand command) {
        return service.register(principal.id(), command);
    }

    /** Staff only (see SecurityConfiguration): withdraws a donation from the donor and from every ranking. */
    @DeleteMapping("/api/donacions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@PathVariable Long id) {
        service.withdraw(id);
    }
}
