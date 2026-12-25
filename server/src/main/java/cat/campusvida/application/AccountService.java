package cat.campusvida.application;

import cat.campusvida.application.mapper.UserMapper;
import cat.campusvida.application.outputDTO.UserInformation;
import cat.campusvida.domain.Role;
import cat.campusvida.persistence.StudentProfileRepository;
import cat.campusvida.persistence.UserRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AccountService {
    private final UserRepository users;
    private final StudentProfileRepository profiles;
    private final UserMapper mapper;

    public AccountService(UserRepository users, StudentProfileRepository profiles, UserMapper mapper) {
        this.users = users;
        this.profiles = profiles;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public UserInformation current(UUID userId) {
        var user = users.findById(userId).filter(u -> u.isEnabled())
                .orElseThrow(() -> new BadCredentialsException("Account unavailable"));
        var profile = user.getRole() == Role.STUDENT ? profiles.findById(userId)
                .orElseThrow(() -> new BadCredentialsException("Account unavailable")) : null;
        return mapper.toInformation(user, profile);
    }
}
