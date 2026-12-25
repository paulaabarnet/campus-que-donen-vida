package cat.campusvida.application.outputDTO;

import java.util.List;

public record PersonDetail(UserInformation estudiant, UniversityInformation universitat,
                           List<ProfileInformation.ProfileDonation> donacions) {
}
