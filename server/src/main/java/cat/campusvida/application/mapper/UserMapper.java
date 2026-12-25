package cat.campusvida.application.mapper;

import cat.campusvida.application.outputDTO.UserInformation;
import cat.campusvida.domain.StudentProfile;
import cat.campusvida.domain.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {
    public UserInformation toInformation(User user, StudentProfile profile) {
        return new UserInformation(user.getId(),
                profile == null ? user.getEmail() : profile.getFirstName(),
                profile == null ? null : profile.getLastName(),
                user.getEmail(), user.getRole().frontendType(),
                profile == null ? null : profile.getUniversity().getId(), user.getCreatedAt());
    }
}
