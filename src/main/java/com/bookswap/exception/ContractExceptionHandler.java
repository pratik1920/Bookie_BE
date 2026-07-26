package com.bookswap.exception;

import com.bookswap.controller.CartController;
import com.bookswap.controller.CheckoutController;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestControllerAdvice(basePackageClasses = {CartController.class, CheckoutController.class})
@Slf4j
public class ContractExceptionHandler {

    @ExceptionHandler(ContractApiException.class)
    public ResponseEntity<ContractErrorResponse> handleContractApiException(ContractApiException ex) {
        String traceId = UUID.randomUUID().toString();
        log.warn("Contract error traceId={} code={} message={}", traceId, ex.getCode(), ex.getMessage());
        return ResponseEntity.status(ex.getStatus())
            .body(new ContractErrorResponse(ex.getCode(), ex.getMessage(), ex.getDetails(), traceId));
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ContractErrorResponse> handleApiException(ApiException ex) {
        String traceId = UUID.randomUUID().toString();
        log.warn("Checkout API error traceId={} code={} message={}", traceId, ex.getCode(), ex.getMessage());
        return ResponseEntity.status(ex.getStatus())
            .body(new ContractErrorResponse(ex.getCode(), ex.getMessage(), ex.getDetails(), traceId));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ContractErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.put(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ContractErrorResponse("VALIDATION_ERROR", "Validation failed", errors, UUID.randomUUID().toString()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ContractErrorResponse> handleNotReadable(HttpMessageNotReadableException ex) {
        String details = ex.getMostSpecificCause() != null ? ex.getMostSpecificCause().getMessage() : ex.getMessage();
        String traceId = UUID.randomUUID().toString();
        log.warn("Checkout bad body traceId={} details={}", traceId, details);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ContractErrorResponse("INVALID_REQUEST_BODY", "Malformed or invalid request body", details, traceId));
    }

    public record ContractErrorResponse(String code, String message, Object details, String traceId) {}
}
