package com.nexalink.isp.common.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MoneyTest {
    @Test
    void roundsHalfUpToTwoPlacesAndSerializesAsDecimalText() {
        assertThat(Money.of("10.125").toJsonValue()).isEqualTo("10.13");
        assertThat(Money.of("10").toJsonValue()).isEqualTo("10.00");
    }

    @Test
    void arithmeticStaysExactAndAtTwoPlaces() {
        assertThat(Money.of("1.25").add(Money.of("0.10"))).isEqualTo(Money.of("1.35"));
        assertThat(Money.of("1.25").multiply(new java.math.BigDecimal("2.5")))
                .isEqualTo(Money.of("3.13"));
    }
}
