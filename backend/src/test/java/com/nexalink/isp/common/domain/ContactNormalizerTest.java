package com.nexalink.isp.common.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class ContactNormalizerTest {
    @Test
    void normalizesSupportedPakistaniMobileForms() {
        assertThat(ContactNormalizer.normalizePakistaniMobile("0300-1234567")).isEqualTo("+923001234567");
        assertThat(ContactNormalizer.normalizePakistaniMobile("+92 300 1234567")).isEqualTo("+923001234567");
        assertThat(ContactNormalizer.normalizePakistaniMobile("923001234567")).isEqualTo("+923001234567");
        assertThat(ContactNormalizer.normalizePakistaniMobile("00923001234567")).isEqualTo("+923001234567");
    }

    @Test
    void normalizesOptionalCnicAndRejectsMalformedValues() {
        assertThat(ContactNormalizer.normalizeCnic("12345-1234567-1")).isEqualTo("1234512345671");
        assertThat(ContactNormalizer.normalizeCnic(" ")).isNull();
        assertThatIllegalArgumentException().isThrownBy(() -> ContactNormalizer.normalizeCnic("123"));
        assertThatIllegalArgumentException().isThrownBy(() -> ContactNormalizer.normalizePakistaniMobile("123"));
    }
}
