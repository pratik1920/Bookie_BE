package com.bookswap.dto.auth;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class ResendOtpRequest {

    @NotNull(message = "Challenge id is required")
    private UUID challengeId;

    private String email;

    private String flow;
}
