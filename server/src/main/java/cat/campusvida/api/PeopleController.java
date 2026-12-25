package cat.campusvida.api;

import cat.campusvida.application.PeopleService;
import cat.campusvida.application.outputDTO.PeoplePage;
import cat.campusvida.application.outputDTO.PersonDetail;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/estudiants")
public class PeopleController {
    private final PeopleService service;

    public PeopleController(PeopleService service) {
        this.service = service;
    }

    @GetMapping
    public PeoplePage list(@RequestParam(required = false) String q, @RequestParam(required = false) Long universitatId,
                           @RequestParam(defaultValue = "1") int pagina, @RequestParam(defaultValue = "15") int mida,
                           @RequestParam(defaultValue = "cognom") String ordre, @RequestParam(defaultValue = "asc") String direccio) {
        return service.list(q, universitatId, pagina, mida, ordre, direccio);
    }

    @GetMapping(value = "/exportacio.csv", produces = "text/csv;charset=UTF-8")
    public ResponseEntity<String> csv() {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"persones.csv\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(service.csv());
    }

    @GetMapping("/{id}")
    public PersonDetail detail(@PathVariable UUID id) {
        return service.detail(id);
    }
}
