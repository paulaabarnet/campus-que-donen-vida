package cat.campusvida.api;

import cat.campusvida.application.UniversityService;
import cat.campusvida.application.outputDTO.UniversityInformation;
import cat.campusvida.application.inputDTO.UniversityCommand;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class UniversityController {
    private final UniversityService service;

    public UniversityController(UniversityService service) {
        this.service = service;
    }

    @GetMapping("/api/universitats")
    public List<UniversityInformation> universities() {
        return service.list();
    }

    @PostMapping("/api/universitats")
    @ResponseStatus(HttpStatus.CREATED)
    public UniversityInformation create(@Valid @RequestBody UniversityCommand command) {
        return service.create(command);
    }

    @PutMapping("/api/universitats/{id}")
    public UniversityInformation update(@PathVariable Long id, @Valid @RequestBody UniversityCommand command) {
        return service.update(id, command);
    }
}
