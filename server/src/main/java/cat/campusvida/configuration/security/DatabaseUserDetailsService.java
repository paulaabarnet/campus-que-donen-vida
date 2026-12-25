package cat.campusvida.configuration.security;

import cat.campusvida.domain.AccountRules;
import cat.campusvida.persistence.UserRepository;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DatabaseUserDetailsService implements UserDetailsService {
    private final UserRepository users;

    public DatabaseUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        var account = users.findByEmail(AccountRules.normalizeEmail(email))
                .orElseThrow(() -> new UsernameNotFoundException("Account unavailable"));
        // UUID is the authenticated identity; the email is only a login credential.
        return org.springframework.security.core.userdetails.User.withUsername(account.getId().toString())
                .password(account.getPasswordHash()).roles(account.getRole().name())
                .disabled(!account.isEnabled()).build();
    }
}
