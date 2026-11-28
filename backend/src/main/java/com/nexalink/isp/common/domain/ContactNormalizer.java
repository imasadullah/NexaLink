package com.nexalink.isp.common.domain;

import java.util.Objects;

/** Normalizes Pakistani mobile numbers and CNIC values per DOC-09 §2.1. */
public final class ContactNormalizer {
    private ContactNormalizer() { }

    public static String normalizeCnic(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String digits = value.replace("-", "").replace(" ", "");
        if (!digits.matches("[0-9]{13}")) {
            throw new IllegalArgumentException("CNIC must contain exactly 13 digits.");
        }
        return digits;
    }

    public static String normalizePakistaniMobile(String value) {
        Objects.requireNonNull(value, "mobile number");
        String compact = value.replace(" ", "").replace("-", "");
        String national;
        if (compact.matches("03[0-9]{9}")) {
            national = "92" + compact.substring(1);
        } else if (compact.matches("\\+923[0-9]{9}")) {
            national = compact.substring(1);
        } else if (compact.matches("923[0-9]{9}")) {
            national = compact;
        } else if (compact.matches("00923[0-9]{9}")) {
            national = compact.substring(2);
        } else {
            throw new IllegalArgumentException("Mobile number must be a Pakistani mobile number.");
        }
        return "+" + national;
    }
}
