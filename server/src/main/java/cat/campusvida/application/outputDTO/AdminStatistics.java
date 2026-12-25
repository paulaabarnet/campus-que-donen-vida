package cat.campusvida.application.outputDTO;

import java.util.List;

public record AdminStatistics(String curs, GeneralStatistics generals, List<RankingRow> perUniversitat,
                              List<CampaignCount> perCampanya, List<MonthCount> perMes) {
    public record CampaignCount(String nom, long n) { }

    public record MonthCount(String mes, long n) { }
}
