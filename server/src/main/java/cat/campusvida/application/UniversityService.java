package cat.campusvida.application;

import cat.campusvida.application.outputDTO.UniversityInformation;
import cat.campusvida.persistence.UniversityRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@org.springframework.validation.annotation.Validated
public class UniversityService {
    private final UniversityRepository universities;

    public UniversityService(UniversityRepository universities) {
        this.universities = universities;
    }

    @Transactional(readOnly = true)
    public List<UniversityInformation> list() {
        return universities.findAllByOrderByIdAsc().stream().map(UniversityService::toInformation).toList();
    }

    @Transactional
    public UniversityInformation create(@jakarta.validation.Valid cat.campusvida.application.inputDTO.UniversityCommand command) {
        if (universities.existsByAbbreviationIgnoreCase(command.sigla())) throw duplicate();
        var university = new cat.campusvida.domain.University(command.nom(), command.sigla(), command.ciutat(), command.numEstudiants());
        return toInformation(universities.saveAndFlush(university));
    }

    @Transactional
    public UniversityInformation update(Long id, @jakarta.validation.Valid cat.campusvida.application.inputDTO.UniversityCommand command) {
        var university = universities.findById(id)
                .orElseThrow(() -> new cat.campusvida.application.exception.NotFoundException("Universitat no trobada."));
        if (universities.existsByAbbreviationIgnoreCaseAndIdNot(command.sigla(), id)) throw duplicate();
        university.update(command.nom(), command.sigla(), command.ciutat(), command.numEstudiants());
        return toInformation(universities.saveAndFlush(university));
    }

    private static cat.campusvida.application.exception.InvalidRequestException duplicate() {
        return new cat.campusvida.application.exception.InvalidRequestException("Ja hi ha una universitat amb aquesta sigla.", "sigla");
    }

    @Transactional(readOnly = true)
    public UniversityInformation get(Long id) {
        return toInformation(universities.findById(id).orElseThrow());
    }

    private static UniversityInformation toInformation(cat.campusvida.domain.University u) {
        return new UniversityInformation(u.getId(), u.getName(), u.getAbbreviation(),
                u.getCity(), u.getStudentCount(), u.isStudentCountEstimated());
    }
}
