package com.twiggy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.springframework.context.annotation.Primary;

/** A clock that stands still until a test moves it. A test class gets it with @Import(MovableClock.class). */
@Primary
public class MovableClock extends Clock {

    private volatile Instant now = Instant.parse("2026-12-24T12:00:00Z");

    public void advance(int seconds) {
        now = now.plusSeconds(seconds);
    }

    @Override
    public Instant instant() { return now; }

    @Override
    public ZoneId getZone() { return ZoneOffset.UTC; }

    @Override
    public Clock withZone(ZoneId zone) { return this; }
}
