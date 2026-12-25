package cat.campusvida.application;

import cat.campusvida.application.exception.TooManyAttemptsException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AttemptLimiter {
    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(10);

    private final Clock clock;
    private final Map<UUID, Deque<Instant>> failures = new ConcurrentHashMap<>();

    public AttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    public void requireAllowed(UUID user) {
        Deque<Instant> queue = failures.get(user);
        if (queue == null) return;
        synchronized (queue) {
            purge(queue);
            if (queue.size() >= MAX_FAILURES) throw new TooManyAttemptsException();
        }
    }

    public void recordFailure(UUID user) {
        Deque<Instant> queue = failures.computeIfAbsent(user, k -> new ArrayDeque<>());
        synchronized (queue) {
            purge(queue);
            queue.addLast(clock.instant());
        }
    }

    public void clear(UUID user) {
        failures.remove(user);
    }

    private void purge(Deque<Instant> queue) {
        Instant limit = clock.instant().minus(WINDOW);
        while (!queue.isEmpty() && !queue.peekFirst().isAfter(limit)) queue.removeFirst();
    }
}
