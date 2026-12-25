package cat.campusvida.api;

import cat.campusvida.application.TotpService;
import cat.campusvida.application.exception.NotFoundException;
import cat.campusvida.persistence.DonationPointRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.util.Map;

/**
 * Tells the web that this server runs with demonstration data, so it can show the one-click demo accounts.
 * Only exists with the {@code demo} profile; otherwise the routes answer 404. It never sends any password.
 */
@RestController
@Profile("demo")
public class DemoController {
    private final DonationPointRepository points;
    private final TotpService totp;
    private final Clock clock;

    public DemoController(DonationPointRepository points, TotpService totp, Clock clock) {
        this.points = points;
        this.totp = totp;
        this.clock = clock;
    }

    @GetMapping("/api/demo")
    public Map<String, Boolean> demo() {
        return Map.of("demo", true);
    }

    /**
     * What the screen of a donation point would show, so codi-exemple.html works on any device of the network.
     * Browsers only compute the code themselves on localhost or HTTPS. Demo only: it hands out valid codes.
     */
    @GetMapping("/api/demo/codi/{pointId}")
    public Map<String, Object> code(@PathVariable Long pointId) {
        var point = points.findById(pointId).orElseThrow(() -> new NotFoundException("Punt de donació no trobat."));
        long remaining = TotpService.STEP_SECONDS - Math.floorMod(clock.instant().getEpochSecond(), TotpService.STEP_SECONDS);
        return Map.of("codi", totp.currentCode(point.getSecret()), "segonsRestants", remaining);
    }
}
