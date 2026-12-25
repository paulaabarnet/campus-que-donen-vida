package cat.campusvida.application;

import cat.campusvida.TestClock;
import cat.campusvida.application.exception.TooManyAttemptsException;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AttemptLimiterTest {
    private final Instant start = Instant.parse("2027-01-20T09:00:00Z");
    private final TestClock clock = new TestClock(start);
    private final AttemptLimiter limiter = new AttemptLimiter(clock);
    private final UUID user = UUID.randomUUID();

    private void fail(int times) { for (int i = 0; i < times; i++) limiter.recordFailure(user); }

    @Test
    void fourFailuresStillAllowed() {
        fail(4);
        assertDoesNotThrow(() -> limiter.requireAllowed(user));
    }

    @Test
    void fifthFailureBlocks() {
        fail(5);
        assertThrows(TooManyAttemptsException.class, () -> limiter.requireAllowed(user));
    }

    @Test
    void blockLastsUntilOldestFailureIsOlderThanTenMinutes() {
        fail(5);
        clock.set(start.plus(Duration.ofMinutes(10)).minusSeconds(1));
        assertThrows(TooManyAttemptsException.class, () -> limiter.requireAllowed(user));
        clock.set(start.plus(Duration.ofMinutes(10)));
        assertDoesNotThrow(() -> limiter.requireAllowed(user));
    }

    @Test
    void usersAreIndependent() {
        fail(5);
        assertDoesNotThrow(() -> limiter.requireAllowed(UUID.randomUUID()));
    }

    @Test
    void clearResetsTheCounter() {
        fail(5);
        limiter.clear(user);
        assertDoesNotThrow(() -> limiter.requireAllowed(user));
    }
}
