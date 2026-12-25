package cat.campusvida.application;

import cat.campusvida.application.exception.DonationPointNotFoundException;
import cat.campusvida.application.exception.DonationTooSoonException;
import cat.campusvida.application.exception.InvalidDonationCodeException;
import cat.campusvida.application.exception.NotFoundException;
import cat.campusvida.application.inputDTO.DonationCommand;
import cat.campusvida.application.outputDTO.DonationInformation;
import cat.campusvida.domain.Campaign;
import cat.campusvida.domain.Donation;
import cat.campusvida.domain.DonationRules;
import cat.campusvida.persistence.*;
import jakarta.validation.Valid;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

@Service
@Validated
public class DonationService {
    private final DonationRepository donations;
    private final DonationPointRepository donationPoints;
    private final CampaignRepository campaigns;
    private final StudentProfileRepository profiles;
    private final TotpService totp;
    private final AttemptLimiter limiter;
    private final Clock clock;

    public DonationService(DonationRepository donations, DonationPointRepository donationPoints,
                           CampaignRepository campaigns, StudentProfileRepository profiles,
                           TotpService totp, AttemptLimiter limiter, Clock clock) {
        this.donations = donations;
        this.donationPoints = donationPoints;
        this.campaigns = campaigns;
        this.profiles = profiles;
        this.totp = totp;
        this.limiter = limiter;
        this.clock = clock;
    }

    @Transactional
    public DonationInformation register(UUID studentId, @Valid DonationCommand command) {
        limiter.requireAllowed(studentId);
        var point = donationPoints.findById(command.puntId()).orElseThrow(DonationPointNotFoundException::new);
        if (!totp.matches(point.getSecret(), command.codi())) {
            limiter.recordFailure(studentId);
            throw new InvalidDonationCodeException();
        }
        // Row lock serialises submissions of the same student (double click, two tabs).
        var student = profiles.findLockedById(studentId).orElseThrow();
        LocalDate today = LocalDate.now(clock);

        donations.findFirstByStudentOrderByDonatedOnDesc(student).ifPresent(last -> {
            LocalDate next = DonationRules.nextAllowedDate(last.getDonatedOn());
            if (today.isBefore(next)) throw new DonationTooSoonException(last.getDonatedOn(), next);
        });

        Campaign campaign = campaigns.findActiveOn(today).stream().findFirst().orElse(null);
        boolean first = !donations.existsByStudentAndDonatedOnBetween(student,
                DonationRules.academicYearStart(today), DonationRules.academicYearEnd(today));
        var points = DonationRules.points(first, campaign == null ? null : campaign.getMultiplier());

        Donation saved = donations.saveAndFlush(new Donation(student, point, campaign, today,
                DonationRules.LITERS, points, clock.instant()));
        limiter.clear(studentId);
        return new DonationInformation(saved.getId(), saved.getDonatedOn(), saved.getLiters(), saved.getPoints(),
                saved.isValidated(), new DonationInformation.PointRef(point.getId(), point.getName()),
                campaign == null ? null
                        : new DonationInformation.CampaignRef(campaign.getId(), campaign.getName(), campaign.getMultiplier()));
    }

    /**
     * Staff withdraw a donation: it disappears from the donor's history, rankings and statistics (all of them are
     * computed from the donations table), and the 2-month interval is measured again from the remaining ones.
     * If it was the scoring donation of its course, the next one of that course becomes the scoring one.
     */
    @Transactional
    public void withdraw(Long donationId) {
        Donation donation = donations.findById(donationId)
                .orElseThrow(() -> new NotFoundException("Donació no trobada."));
        var student = profiles.findLockedById(donation.getStudent().getId()).orElseThrow();
        LocalDate day = donation.getDonatedOn();
        donations.delete(donation);
        donations.flush();

        boolean first = true;
        for (Donation remaining : donations.findCourseDonations(student,
                DonationRules.academicYearStart(day), DonationRules.academicYearEnd(day))) {
            Campaign campaign = remaining.getCampaign();
            remaining.rescore(DonationRules.points(first, campaign == null ? null : campaign.getMultiplier()));
            first = false;
        }
        limiter.clear(student.getId());
    }
}
