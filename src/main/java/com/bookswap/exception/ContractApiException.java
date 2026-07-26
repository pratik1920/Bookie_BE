package com.bookswap.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class ContractApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final Object details;

    public ContractApiException(HttpStatus status, String code, String message, Object details) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = details;
    }
}

