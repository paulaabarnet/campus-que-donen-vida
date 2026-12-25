package cat.campusvida.application;

import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;

@Service
public final class TotpService {
    public static final int STEP_SECONDS = 300;
    public static final int DIGITS = 6;

    private final Clock clock;

    public TotpService(Clock clock) {
        this.clock = clock;
    }

    /** RFC 4226 HOTP (HMAC-SHA1, dynamic truncation). */
    public static String hotp(byte[] key, long counter, int digits) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(counter).array());
            int offset = hash[hash.length - 1] & 0x0f;
            int binary = ((hash[offset] & 0x7f) << 24) | ((hash[offset + 1] & 0xff) << 16)
                    | ((hash[offset + 2] & 0xff) << 8) | (hash[offset + 3] & 0xff);
            long modulus = 1;
            for (int i = 0; i < digits; i++) modulus *= 10;
            return String.format("%0" + digits + "d", binary % modulus);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public String codeAt(String secret, Instant at) {
        return hotp(secret.getBytes(StandardCharsets.UTF_8), Math.floorDiv(at.getEpochSecond(), STEP_SECONDS), DIGITS);
    }

    public String currentCode(String secret) {
        return codeAt(secret, clock.instant());
    }

    /** Accepts the current and the previous window only. */
    public boolean matches(String secret, String code) {
        if (code == null || code.length() != DIGITS) return false;
        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        byte[] given = code.getBytes(StandardCharsets.US_ASCII);
        Instant now = clock.instant();
        boolean current = MessageDigest.isEqual(given, codeAt(secret, now).getBytes(StandardCharsets.US_ASCII));
        boolean previous = MessageDigest.isEqual(given,
                codeAt(secret, now.minusSeconds(STEP_SECONDS)).getBytes(StandardCharsets.US_ASCII));
        return current | previous;
    }
}
