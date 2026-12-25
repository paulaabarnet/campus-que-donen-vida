package cat.campusvida;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

public class TestClock extends Clock {
    private volatile Instant now;

    public TestClock(Instant start) { this.now = start; }

    public void set(Instant instant) { this.now = instant; }

    public void advance(Duration duration) { this.now = now.plus(duration); }

    @Override public ZoneId getZone() { return ZoneId.of("Europe/Madrid"); }
    @Override public Clock withZone(ZoneId zone) { return this; }
    @Override public Instant instant() { return now; }
}
