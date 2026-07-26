package com.bookswap.controller;

import com.bookswap.dto.auth.AuthResponse;
import com.bookswap.dto.auth.LoginRequest;
import com.bookswap.dto.auth.OtpChallengeResponse;
import com.bookswap.dto.auth.RegisterRequest;
import com.bookswap.dto.auth.ResendOtpRequest;
import com.bookswap.dto.auth.VerifyOtpRequest;
import com.bookswap.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "OTP-first register and login endpoints")
public class AuthController {

    private final AuthService authService;

    @PostMapping({"/register", "/register/request-otp"})
    @Operation(summary = "Request an OTP for registration")
    public ResponseEntity<OtpChallengeResponse> requestRegisterOtp(
        @Valid @RequestBody RegisterRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.requestRegistrationOtp(
            request,
            extractClientIp(httpRequest),
            extractUserAgent(httpRequest)
        ));
    }

    @PostMapping("/register/verify-otp")
    @Operation(summary = "Verify a registration OTP and create the user")
    public ResponseEntity<AuthResponse> verifyRegisterOtp(@Valid @RequestBody VerifyOtpRequest request) {
        return ResponseEntity.ok(authService.verifyRegistrationOtp(request));
    }

    @PostMapping({"/login", "/login/request-otp"})
    @Operation(summary = "Request an OTP for login")
    public ResponseEntity<OtpChallengeResponse> requestLoginOtp(
        @Valid @RequestBody LoginRequest request,
        HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(authService.requestLoginOtp(
            request,
            extractClientIp(httpRequest),
            extractUserAgent(httpRequest)
        ));
    }

    @PostMapping("/login/verify-otp")
    @Operation(summary = "Verify a login OTP and receive a JWT")
    public ResponseEntity<AuthResponse> verifyLoginOtp(@Valid @RequestBody VerifyOtpRequest request) {
        return ResponseEntity.ok(authService.verifyLoginOtp(request));
    }

    @PostMapping("/otp/resend")
    @Operation(summary = "Resend an OTP challenge (generic)")
    public ResponseEntity<OtpChallengeResponse> resendOtp(@Valid @RequestBody ResendOtpRequest request) {
        return ResponseEntity.ok(authService.resendOtp(request));
    }

    @PostMapping("/login/resend-otp")
    @Operation(summary = "Resend an OTP for login flow")
    public ResponseEntity<OtpChallengeResponse> resendLoginOtp(@Valid @RequestBody ResendOtpRequest request) {
        return ResponseEntity.ok(authService.resendOtp(request));
    }

    @PostMapping("/register/resend-otp")
    @Operation(summary = "Resend an OTP for registration flow")
    public ResponseEntity<OtpChallengeResponse> resendRegisterOtp(@Valid @RequestBody ResendOtpRequest request) {
        return ResponseEntity.ok(authService.resendOtp(request));
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private String extractUserAgent(HttpServletRequest request) {
        return request.getHeader("User-Agent");
    }
}
