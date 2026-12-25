package cat.campusvida.application;

import cat.campusvida.application.outputDTO.*;
import cat.campusvida.domain.DonationRules;
import cat.campusvida.persistence.CampaignRepository;
import cat.campusvida.persistence.DonationRepository;
import cat.campusvida.persistence.StudentProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

/** The signed-in donor's own view: history, university, standing and what a new donation would do. */
@Service
public class ProfileService {
    private final AccountService accounts;
    private final UniversityService universities;
    private final RankingService ranking;
    private final StudentProfileRepository profiles;
    private final DonationRepository donations;
    private final CampaignRepository campaigns;
    private final Clock clock;

    public ProfileService(AccountService accounts, UniversityService universities, RankingService ranking,
                          StudentProfileRepository profiles, DonationRepository donations,
                          CampaignRepository campaigns, Clock clock) {
        this.accounts = accounts;
        this.universities = universities;
        this.ranking = ranking;
        this.profiles = profiles;
        this.donations = donations;
        this.campaigns = campaigns;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public ProfileInformation profile(UUID studentId) {
        var student = profiles.findById(studentId).orElseThrow();
        Long universityId = student.getUniversity().getId();
        var standing = ranking.ranking(null);
        return new ProfileInformation(accounts.current(studentId), universities.get(universityId), history(studentId),
                standing.files().stream().filter(r -> r.id().equals(universityId)).findFirst().orElse(null),
                standing.curs());
    }

    /** The student's donations, newest first, with their point and campaign. */
    @Transactional(readOnly = true)
    public java.util.List<ProfileInformation.ProfileDonation> history(UUID studentId) {
        var student = profiles.findById(studentId).orElseThrow();
        return donations.findProfileDonations(student).stream().map(d -> new ProfileInformation.ProfileDonation(
                d.getId(), d.getDonatedOn(), d.getLiters(), d.getPoints(), d.isValidated(),
                new DonationPointInformation(d.getPoint().getId(), d.getPoint().getName(), d.getPoint().getKind(),
                        d.getPoint().getAddress(), d.getPoint().getSchedule()),
                d.getCampaign() == null ? null : CampaignService.toInformation(d.getCampaign()))).toList();
    }

    /** @param date the day to evaluate; null means today in the server's clock. */
    @Transactional(readOnly = true)
    public ForecastInformation forecast(UUID studentId, LocalDate date) {
        LocalDate day = date == null ? LocalDate.now(clock) : date;
        var student = profiles.findById(studentId).orElseThrow();
        boolean first = !donations.existsByStudentAndDonatedOnBetween(student,
                DonationRules.academicYearStart(day), DonationRules.academicYearEnd(day));
        var campaign = campaigns.findActiveOn(day).stream().findFirst()
                .map(c -> new DonationInformation.CampaignRef(c.getId(), c.getName(), c.getMultiplier())).orElse(null);
        return new ForecastInformation(first, campaign);
    }
}
