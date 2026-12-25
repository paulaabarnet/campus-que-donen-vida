package cat.campusvida.configuration.security;

import java.io.Serializable;
import java.security.Principal;
import java.util.UUID;

// Session state intentionally contains neither a password nor its hash nor JPA entities.
public record SessionUser(UUID id) implements Principal, Serializable {
    @Override
    public String getName() {
        return id.toString();
    }
}
