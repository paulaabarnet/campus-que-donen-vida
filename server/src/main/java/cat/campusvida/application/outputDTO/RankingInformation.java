package cat.campusvida.application.outputDTO;

import java.time.Instant;
import java.util.List;

public record RankingInformation(String curs, List<RankingRow> files, Instant actualitzat) {
}
