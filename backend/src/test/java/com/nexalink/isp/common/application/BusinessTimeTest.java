package com.nexalink.isp.common.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

class BusinessTimeTest {
    @Test
    void derivesBusinessDateFromInjectedClockAndZone() {
        var time = new BusinessTime(Clock.fixed(Instant.parse("2026-11-27T20:30:00Z"), ZoneId.of("UTC")),
                ZoneId.of("Asia/Karachi"));

        assertThat(time.today()).hasToString("2026-11-28");
        assertThat(time.currentBusinessTime().getZone()).isEqualTo(ZoneId.of("Asia/Karachi"));
    }
}
