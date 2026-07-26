package com.bookswap.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "jwt")
@Getter
@Setter
public class JwtConfig {
    private String secret = "dev-secret-change-in-production-min-256-bits-long";
    private long expiration = 86400000L;
}

