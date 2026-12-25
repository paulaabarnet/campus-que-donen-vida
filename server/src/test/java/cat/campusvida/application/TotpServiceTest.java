package cat.campusvida.application;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class TotpServiceTest {
    private static final String SECRET = "demo-secret-punt-1-not-for-production";
    private static final String PINNED_CODE = "563127";
    private static final byte[] RFC_KEY = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    private static TotpService at(Instant instant) {
        return new TotpService(Clock.fixed(instant, ZoneOffset.UTC));
    }

    @Test
    void hotpMatchesRfc4226Vectors() {
        assertEquals("755224", TotpService.hotp(RFC_KEY, 0, 6));
        assertEquals("287082", TotpService.hotp(RFC_KEY, 1, 6));
        assertEquals("359152", TotpService.hotp(RFC_KEY, 2, 6));
    }

    @Test
    void hotpMatchesRfc6238EightDigitVectors() {
        assertEquals("94287082", TotpService.hotp(RFC_KEY, 1, 8));
        assertEquals("07081804", TotpService.hotp(RFC_KEY, 37037036L, 8));
    }

    @Test
    void codeIsStableInsideAFiveMinuteWindowAndChangesAfter() {
        var totp = at(Instant.EPOCH);
        Instant start = Instant.ofEpochSecond(300 * 5_000_000L);
        assertEquals(totp.codeAt(SECRET, start), totp.codeAt(SECRET, start.plusSeconds(299)));
        assertNotEquals(totp.codeAt(SECRET, start), totp.codeAt(SECRET, start.plusSeconds(300)));
    }

    @Test
    void demoSecretHasPinnedCode() {
        assertEquals(PINNED_CODE, at(Instant.EPOCH).codeAt(SECRET, Instant.parse("2026-11-19T10:00:00Z")));
    }

    @Test
    void matchesAcceptsCurrentAndPreviousWindowOnly() {
        Instant now = Instant.parse("2026-11-19T10:02:00Z");
        var totp = at(now);
        assertTrue(totp.matches(SECRET, totp.codeAt(SECRET, now)));
        assertTrue(totp.matches(SECRET, totp.codeAt(SECRET, now.minusSeconds(300))));
        assertFalse(totp.matches(SECRET, totp.codeAt(SECRET, now.minusSeconds(600))));
        assertFalse(totp.matches(SECRET, totp.codeAt(SECRET, now.plusSeconds(300))));
    }

    @Test
    void matchesRejectsMalformedAndForeignCodes() {
        Instant now = Instant.parse("2026-11-19T10:02:00Z");
        var totp = at(now);
        for (String bad : new String[]{null, "", "12345", "1234567", "abcdef"}) assertFalse(totp.matches(SECRET, bad));
        assertFalse(totp.matches(SECRET, totp.codeAt("demo-secret-punt-2-not-for-production", now)));
    }
}
