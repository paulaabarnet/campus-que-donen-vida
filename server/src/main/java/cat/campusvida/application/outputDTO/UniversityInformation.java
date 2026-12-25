package cat.campusvida.application.outputDTO;

public record UniversityInformation(Long id, String nom, String sigla, String ciutat,
                                    int numEstudiants, boolean estudiantsOrientatius) {
}
