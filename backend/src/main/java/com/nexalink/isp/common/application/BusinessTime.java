package com.nexalink.isp.common.application;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Objects;

/** Business-calendar operations derived from the injected UTC clock. */
public final class BusinessTime {
    private final Clock clock;
    private final ZoneId businessZone;

    public BusinessTime(Clock clock, ZoneId businessZone) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.businessZone = Objects.requireNonNull(businessZone, "businessZone");
    }

    public LocalDate today() {
        return LocalDate.now(clock.withZone(businessZone));
    }

    public ZonedDateTime currentBusinessTime() {
        return ZonedDateTime.now(clock.withZone(businessZone));
    }

    public ZoneId businessZone() {
        return businessZone;
    }
}
