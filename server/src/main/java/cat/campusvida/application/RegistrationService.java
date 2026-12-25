package cat.campusvida.application;

import cat.campusvida.application.exception.DuplicateEmailException;
import cat.campusvida.application.exception.UniversityNotFoundException;
import cat.campusvida.application.inputDTO.RegistrationCommand;
import cat.campusvida.application.mapper.UserMapper;
import cat.campusvida.application.outputDTO.UserInformation;
import cat.campusvida.domain.StudentProfile;
import cat.campusvida.domain.User;
import cat.campusvida.persistence.*;
import jakarta.validation.Valid;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
public class RegistrationService {
    private final UserRepository users;
    private final StudentProfileRepository profiles;
    private final UniversityRepository universities;
    private final PasswordEncoder passwords;
    private final UserMapper mapper;

    public RegistrationService(UserRepository users, StudentProfileRepository profiles,
                               UniversityRepository universities, PasswordEncoder passwords, UserMapper mapper) {
        this.users = users;
        this.profiles = profiles;
        this.universities = universities;
        this.passwords = passwords;
        this.mapper = mapper;
    }

    @Transactional
    public UserInformation register(@Valid RegistrationCommand command) {
        var university = universities.findById(command.universitatId())
                .orElseThrow(UniversityNotFoundException::new);
        if (users.existsByEmail(command.email())) throw new DuplicateEmailException();
        User user = User.student(command.email(), passwords.encode(command.contrasenya()));
        try {
            // Flush here so a concurrent email collision is translated before inserting the profile.
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException constraint
                        && constraint.getKind() == ConstraintViolationException.ConstraintKind.UNIQUE) {
                    throw new DuplicateEmailException();
                }
            }
            throw ex;
        }
        StudentProfile profile = profiles.saveAndFlush(
                new StudentProfile(user, command.nom(), command.cognom(), university));
        return mapper.toInformation(user, profile);
    }
}
