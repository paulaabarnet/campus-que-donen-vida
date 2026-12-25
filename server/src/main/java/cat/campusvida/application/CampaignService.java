package cat.campusvida.application;

import cat.campusvida.application.exception.CampaignNotFoundException;
import cat.campusvida.application.exception.InvalidRequestException;
import cat.campusvida.application.inputDTO.CampaignCommand;
import cat.campusvida.application.outputDTO.CampaignInformation;
import cat.campusvida.domain.Campaign;
import cat.campusvida.persistence.CampaignRepository;
import jakarta.validation.Valid;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.math.RoundingMode;
import java.util.List;

@Service
@Validated
public class CampaignService {
    private final CampaignRepository campaigns;

    public CampaignService(CampaignRepository campaigns) {
        this.campaigns = campaigns;
    }

    @Transactional(readOnly = true)
    public List<CampaignInformation> list() {
        return campaigns.findAllByOrderByStartsOnAscIdAsc().stream().map(CampaignService::toInformation).toList();
    }

    @Transactional
    public CampaignInformation create(@Valid CampaignCommand command) {
        if (command.dataFi().isBefore(command.dataInici())) {
            throw new InvalidRequestException("La data de fi ha de ser igual o posterior a la d'inici.", "fi");
        }
        var campaign = new Campaign(command.nom(), command.dataInici(), command.dataFi(),
                command.multiplicador().setScale(2, RoundingMode.HALF_UP), command.descripcio());
        return toInformation(campaigns.saveAndFlush(campaign));
    }

    /**
     * Only affects donations registered from now on. Points already granted keep the multiplier they were
     * granted with, so switching a campaign off never rewrites history.
     */
    @Transactional
    public CampaignInformation setActive(Long id, boolean active) {
        var campaign = campaigns.findById(id).orElseThrow(CampaignNotFoundException::new);
        campaign.setActive(active);
        return toInformation(campaigns.saveAndFlush(campaign));
    }

    static CampaignInformation toInformation(Campaign c) {
        return new CampaignInformation(c.getId(), c.getName(), c.getStartsOn(), c.getEndsOn(),
                c.getMultiplier(), c.isActive(), c.getDescription());
    }
}
