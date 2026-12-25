package cat.campusvida.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Month;

public final class DonationRules {
    public static final BigDecimal LITERS = new BigDecimal("0.45");
    public static final BigDecimal BASE_POINTS = new BigDecimal("10");
    public static final int MIN_INTERVAL_MONTHS = 2;

    private DonationRules() { }

    public static LocalDate nextAllowedDate(LocalDate lastDonation) {
        return lastDonation.plusMonths(MIN_INTERVAL_MONTHS);
    }

    public static LocalDate academicYearStart(LocalDate date) {
        int year = date.getMonthValue() >= Month.SEPTEMBER.getValue() ? date.getYear() : date.getYear() - 1;
        return LocalDate.of(year, Month.SEPTEMBER, 1);
    }

    /** «2026-2027» for any date between 1 September 2026 and 31 August 2027. */
    public static String academicYearLabel(LocalDate date) {
        int start = academicYearStart(date).getYear();
        return start + "-" + (start + 1);
    }

    /** First day of the course named «2026-2027», or empty when the label is not a real consecutive-year course. */
    public static java.util.Optional<LocalDate> academicYearStart(String label) {
        if (label == null || !label.matches("\\d{4}-\\d{4}")) return java.util.Optional.empty();
        int from = Integer.parseInt(label.substring(0, 4)), to = Integer.parseInt(label.substring(5));
        return to == from + 1 ? java.util.Optional.of(LocalDate.of(from, Month.SEPTEMBER, 1)) : java.util.Optional.empty();
    }

    public static LocalDate academicYearEnd(LocalDate date) {
        return academicYearStart(date).plusYears(1).minusDays(1);
    }

    public static BigDecimal points(boolean firstOfAcademicYear, BigDecimal campaignMultiplier) {
        if (!firstOfAcademicYear) return BigDecimal.ZERO.setScale(2);
        BigDecimal multiplier = campaignMultiplier == null ? BigDecimal.ONE : campaignMultiplier;
        return BASE_POINTS.multiply(multiplier).setScale(2, RoundingMode.HALF_UP);
    }
}
