package com.synergy.bookshop.support;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Управляемые часы для тестов сроков аренды и напоминаний.
 */
public class MutableClock extends Clock {

    private Instant instant;
    private final ZoneId zone;

    public MutableClock(Instant instant, ZoneId zone) {
        this.instant = instant;
        this.zone = zone;
    }

    public static MutableClock at(LocalDateTime dateTime) {
        return new MutableClock(dateTime.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    }

    public void setLocalDateTime(LocalDateTime dateTime) {
        this.instant = dateTime.toInstant(ZoneOffset.UTC);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return new MutableClock(instant, zone);
    }

    @Override
    public Instant instant() {
        return instant;
    }
}
