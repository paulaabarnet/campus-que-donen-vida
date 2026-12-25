package cat.campusvida.application.inputDTO;

import jakarta.validation.constraints.NotNull;

public record CampaignStatusCommand(@NotNull(message = "Indica si la campanya està activa.") Boolean activa) {
}
