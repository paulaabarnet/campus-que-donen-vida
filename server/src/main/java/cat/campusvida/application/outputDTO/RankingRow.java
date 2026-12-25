package cat.campusvida.application.outputDTO;

import java.math.BigDecimal;

/** One university's standing in a course. {@code puntuacio} is points per 1,000 students. */
public record RankingRow(Long id, String nom, String sigla, String ciutat, int numEstudiants, long registrats,
                         long donants, long donacions, BigDecimal puntsTotals, BigDecimal litresTotals,
                         BigDecimal puntuacio, int posicio) {
}
