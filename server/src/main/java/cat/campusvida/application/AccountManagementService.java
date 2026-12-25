package cat.campusvida.application;

import cat.campusvida.application.exception.InvalidRequestException;
import cat.campusvida.application.exception.UniversityNotFoundException;
import cat.campusvida.application.exception.WrongPasswordException;
import cat.campusvida.application.inputDTO.PasswordChangeCommand;
import cat.campusvida.application.inputDTO.ProfileUpdateCommand;
import cat.campusvida.application.outputDTO.AccountExport;
import cat.campusvida.application.outputDTO.UserInformation;
import cat.campusvida.application.mapper.UserMapper;
import cat.campusvida.persistence.StudentProfileRepository;
import cat.campusvida.persistence.UniversityRepository;
import cat.campusvida.persistence.UserRepository;
import jakarta.validation.Valid;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.UUID;

/** The donor managing their own account: details, password, a copy of their data, and deletion. */
@Service
@Validated
public class AccountManagementService {
    private final UserRepository users;
    private final StudentProfileRepository profiles;
    private final UniversityRepository universities;
    private final PasswordEncoder passwords;
    private final UserMapper mapper;
    private final AccountService accounts;
    private final UniversityService universityInformation;
    private final ProfileService profileService;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public AccountManagementService(UserRepository users, StudentProfileRepository profiles, UniversityRepository universities,
                                    PasswordEncoder passwords, UserMapper mapper, AccountService accounts,
                                    UniversityService universityInformation, ProfileService profileService,
                                    JdbcTemplate jdbc, Clock clock) {
        this.users = users;
        this.profiles = profiles;
        this.universities = universities;
        this.passwords = passwords;
        this.mapper = mapper;
        this.accounts = accounts;
        this.universityInformation = universityInformation;
        this.profileService = profileService;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional
    public UserInformation update(UUID studentId, @Valid ProfileUpdateCommand command) {
        var profile = profiles.findLockedById(studentId).orElseThrow();
        if (!profile.getUniversity().getId().equals(command.universitatId())) {
            var university = universities.findById(command.universitatId()).orElseThrow(UniversityNotFoundException::new);
            Boolean donated = jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM donations WHERE student_id = ? AND validated)",
                    Boolean.class, studentId);
            if (Boolean.TRUE.equals(donated)) {
                throw new InvalidRequestException("No pots canviar d'universitat un cop tens donacions validades: "
                        + "els punts ja compten per a l'actual.", "universitat");
            }
            profile.moveTo(university);
        }
        profile.rename(command.nom(), command.cognom());
        return mapper.toInformation(profile.getUser(), profile);
    }

    @Transactional
    public void changePassword(UUID userId, @Valid PasswordChangeCommand command) {
        var user = users.findById(userId).orElseThrow();
        boolean tooLong = command.actual().getBytes(StandardCharsets.UTF_8).length > 72;
        if (tooLong || !passwords.matches(command.actual(), user.getPasswordHash())) throw new WrongPasswordException();
        user.changePassword(passwords.encode(command.nova()));
    }

    @Transactional(readOnly = true)
    public AccountExport export(UUID studentId) {
        var profile = profiles.findById(studentId).orElseThrow();
        var donations = profileService.history(studentId).stream()
                .map(d -> new AccountExport.ExportedDonation(d.data(), d.validada(), d.litres(), d.puntsGenerats(),
                        d.punt() == null ? null : d.punt().nom(), d.campanya() == null ? null : d.campanya().nom()))
                .toList();
        return new AccountExport(clock.instant(), accounts.current(studentId),
                universityInformation.get(profile.getUniversity().getId()), donations);
    }

    /** Removes the account; the database cascades to the profile, donations and recovery links. */
    @Transactional
    public void delete(UUID studentId) {
        jdbc.update("DELETE FROM users WHERE id = ? AND role = 'STUDENT'", studentId);
    }
}
