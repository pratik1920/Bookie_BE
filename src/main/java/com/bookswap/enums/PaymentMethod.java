package com.bookswap.enums;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum PaymentMethod {
    CARD,
    UPI,
    CASH;

    @JsonCreator
    public static PaymentMethod fromValue(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return PaymentMethod.valueOf(value.trim().toUpperCase());
    }
}
