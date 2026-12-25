package cat.campusvida.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class DonationRulesTest {
    private static LocalDate d(String s) { return LocalDate.parse(s); }

    @Test
    void nextAllowedDateAddsTwoCalendarMonths() {
        assertEquals(d("2026-12-14"), DonationRules.nextAllowedDate(d("2026-10-14")));
        assertEquals(d("2027-02-28"), DonationRules.nextAllowedDate(d("2026-12-31")));
    }

    @Test
    void academicYearStartRollsOverOnSeptemberFirst() {
        assertEquals(d("2025-09-01"), DonationRules.academicYearStart(d("2026-08-31")));
        assertEquals(d("2026-09-01"), DonationRules.academicYearStart(d("2026-09-01")));
        assertEquals(d("2026-09-01"), DonationRules.academicYearStart(d("2027-01-20")));
    }

    @Test
    void academicYearEndIsAugustThirtyFirst() {
        assertEquals(d("2027-08-31"), DonationRules.academicYearEnd(d("2026-09-01")));
        assertEquals(d("2027-08-31"), DonationRules.academicYearEnd(d("2027-08-31")));
    }

    @Test
    void pointsOnlyForFirstDonationOfTheYear() {
        assertPoints("10.00", DonationRules.points(true, null));
        assertPoints("20.00", DonationRules.points(true, new BigDecimal("2.0")));
        assertPoints("15.00", DonationRules.points(true, new BigDecimal("1.5")));
        assertPoints("0.00", DonationRules.points(false, new BigDecimal("2.0")));
    }

    private static void assertPoints(String expected, BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual));
        assertEquals(2, actual.scale());
    }
}
