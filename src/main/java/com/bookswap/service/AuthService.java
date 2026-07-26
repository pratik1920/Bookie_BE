package com.bookswap.service;

import com.bookswap.dto.auth.AuthResponse;
import com.bookswap.dto.auth.LoginRequest;
import com.bookswap.dto.auth.OtpChallengeResponse;
import com.bookswap.dto.auth.RegisterRequest;
import com.bookswap.dto.auth.ResendOtpRequest;
import com.bookswap.dto.auth.VerifyOtpRequest;
import com.bookswap.entity.OtpChallenge;
import com.bookswap.entity.User;
import com.bookswap.enums.OtpChallengeStatus;
import com.bookswap.enums.OtpPurpose;
import com.bookswap.exception.ApiException;
import com.bookswap.mapper.BookListingMapper;
import com.bookswap.repository.OtpChallengeRepository;
import com.bookswap.repository.UserRepository;
import com.bookswap.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private static final int OTP_LENGTH = 6;
    private static final int OTP_EXPIRY_MINUTES = 5;
    private static final int OTP_MAX_ATTEMPTS = 5;
    private static final int OTP_RESEND_LIMIT = 3;
    private static final int OTP_RESEND_COOLDOWN_SECONDS = 45;
    private static final int EMAIL_RATE_LIMIT_WINDOW_MINUTES = 15;
    private static final int EMAIL_RATE_LIMIT_MAX = 5;
    private static final int IP_RATE_LIMIT_MAX = 10;

    private final UserRepository userRepository;
    private final OtpChallengeRepository otpChallengeRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final BookListingMapper mapper;
    private final OtpEmailService otpEmailService;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public OtpChallengeResponse requestRegistrationOtp(RegisterRequest request, String clientIp, String userAgent) {
        String email = normalizeEmail(request.getEmail());

        if (userRepository.existsByEmailIgnoreCaseAndEmailVerifiedTrue(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_REGISTERED", "Email already registered");
        }

        enforceRateLimit(email, clientIp, OtpPurpose.SIGNUP);

        String otp = generateOtp();
        OtpChallenge challenge = otpChallengeRepository.save(OtpChallenge.builder()
            .email(email)
            .purpose(OtpPurpose.SIGNUP)
            .otpHash(passwordEncoder.encode(otp))
            .expiresAt(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES))
            .maxAttempts(OTP_MAX_ATTEMPTS)
            .attemptsUsed(0)
            .resendCount(0)
            .status(OtpChallengeStatus.PENDING)
            .ip(clientIp)
            .userAgent(userAgent)
            .lastOtpSentAt(LocalDateTime.now())
            .signupName(request.getName())
            .signupPasswordHash(passwordEncoder.encode(request.getPassword()))
            .signupUniversity(request.getUniversity())
            .signupAddress(request.getAddress())
            .signupUpiId(request.getUpiId())
            .build());
        log.info("OTP generated for SIGNUP challenge {} email {}", challenge.getId(), challenge.getEmail());

        try {
            otpEmailService.sendOtpEmail(challenge, otp);
            invalidatePendingChallenges(email, OtpPurpose.SIGNUP, challenge.getId());
        } catch (MailAuthenticationException ex) {
            challenge.setStatus(OtpChallengeStatus.EXPIRED);
            otpChallengeRepository.save(challenge);
            log.warn("SMTP authentication failed for SIGNUP challenge {} email {}", challenge.getId(), challenge.getEmail(), ex);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_AUTH_FAILED",
                "Email authentication failed. Configure SMTP username and app password.");
        } catch (RuntimeException ex) {
            challenge.setStatus(OtpChallengeStatus.EXPIRED);
            otpChallengeRepository.save(challenge);
            log.warn("OTP delivery failed for SIGNUP challenge {} email {}", challenge.getId(), challenge.getEmail());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_DELIVERY_FAILED", "Unable to deliver OTP email");
        }

        return toChallengeResponse(challenge, "OTP sent successfully");
    }

    @Transactional
    public AuthResponse verifyRegistrationOtp(VerifyOtpRequest request) {
        OtpChallenge challenge = loadChallenge(request.getChallengeId(), OtpPurpose.SIGNUP);
        verifyOtpOrThrow(challenge, request.getOtp());

        if (userRepository.existsByEmailIgnoreCase(challenge.getEmail())) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_ALREADY_REGISTERED", "Email already registered");
        }

        challenge.setStatus(OtpChallengeStatus.VERIFIED);
        otpChallengeRepository.save(challenge);

        User user = userRepository.save(User.builder()
            .name(challenge.getSignupName())
            .email(challenge.getEmail())
            .emailVerified(true)
            .emailVerifiedAt(LocalDateTime.now())
            .password(challenge.getSignupPasswordHash())
            .university(challenge.getSignupUniversity())
            .address(challenge.getSignupAddress())
            .upiId(challenge.getSignupUpiId())
            .initials(computeInitials(challenge.getSignupName()))
            .rating(0.0)
            .totalSales(0)
            .memberSince(String.valueOf(Year.now().getValue()))
            .build());

        challenge.setStatus(OtpChallengeStatus.CONSUMED);
        otpChallengeRepository.save(challenge);
        log.info("OTP verified for SIGNUP challenge {} email {}", challenge.getId(), challenge.getEmail());

        return buildAuthResponse(user);
    }

    @Transactional
    public OtpChallengeResponse requestLoginOtp(LoginRequest request, String clientIp, String userAgent) {
        String email = normalizeEmail(request.getEmail());
        User user = userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> invalidCredentials());

        if (!user.isEmailVerified() || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw invalidCredentials();
        }

        enforceRateLimit(email, clientIp, OtpPurpose.LOGIN);

        String otp = generateOtp();
        OtpChallenge challenge = otpChallengeRepository.save(OtpChallenge.builder()
            .email(email)
            .purpose(OtpPurpose.LOGIN)
            .otpHash(passwordEncoder.encode(otp))
            .expiresAt(LocalDateTime.now().plusMinutes(OTP_EXPIRY_MINUTES))
            .maxAttempts(OTP_MAX_ATTEMPTS)
            .attemptsUsed(0)
            .resendCount(0)
            .status(OtpChallengeStatus.PENDING)
            .ip(clientIp)
            .userAgent(userAgent)
            .lastOtpSentAt(LocalDateTime.now())
            .build());
        log.info("OTP generated for LOGIN challenge {} email {}", challenge.getId(), challenge.getEmail());

        try {
            otpEmailService.sendOtpEmail(challenge, otp);
            invalidatePendingChallenges(email, OtpPurpose.LOGIN, challenge.getId());
        } catch (MailAuthenticationException ex) {
            challenge.setStatus(OtpChallengeStatus.EXPIRED);
            otpChallengeRepository.save(challenge);
            log.warn("SMTP authentication failed for LOGIN challenge {} email {}", challenge.getId(), challenge.getEmail(), ex);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_AUTH_FAILED",
                "Email authentication failed. Configure SMTP username and app password.");
        } catch (RuntimeException ex) {
            challenge.setStatus(OtpChallengeStatus.EXPIRED);
            otpChallengeRepository.save(challenge);
            log.warn("OTP delivery failed for LOGIN challenge {} email {}", challenge.getId(), challenge.getEmail());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_DELIVERY_FAILED", "Unable to deliver OTP email");
        }

        return toChallengeResponse(challenge, "OTP sent successfully");
    }

    @Transactional
    public AuthResponse verifyLoginOtp(VerifyOtpRequest request) {
        OtpChallenge challenge = loadChallenge(request.getChallengeId(), OtpPurpose.LOGIN);
        verifyOtpOrThrow(challenge, request.getOtp());

        User user = userRepository.findByEmailIgnoreCase(challenge.getEmail())
            .orElseThrow(() -> invalidCredentials());

        challenge.setStatus(OtpChallengeStatus.VERIFIED);
        otpChallengeRepository.save(challenge);

        challenge.setStatus(OtpChallengeStatus.CONSUMED);
        otpChallengeRepository.save(challenge);
        log.info("OTP verified for LOGIN challenge {} email {}", challenge.getId(), challenge.getEmail());

        return buildAuthResponse(user);
    }

    @Transactional
    public OtpChallengeResponse resendOtp(ResendOtpRequest request) {
        OtpChallenge challenge = otpChallengeRepository.findById(request.getChallengeId())
            .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "OTP_INVALID", "Invalid OTP challenge"));

        validateChallengeActive(challenge);

        if (challenge.getResendCount() >= OTP_RESEND_LIMIT) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many OTP resend attempts");
        }

        LocalDateTime now = LocalDateTime.now();
        if (challenge.getLastOtpSentAt() != null
            && Duration.between(challenge.getLastOtpSentAt(), now).getSeconds() < OTP_RESEND_COOLDOWN_SECONDS) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "OTP_RESEND_TOO_SOON", "Please wait before requesting another OTP");
        }

        String oldOtpHash = challenge.getOtpHash();
        LocalDateTime oldExpiresAt = challenge.getExpiresAt();
        int oldResendCount = challenge.getResendCount();
        LocalDateTime oldLastSentAt = challenge.getLastOtpSentAt();

        String otp = generateOtp();
        challenge.setOtpHash(passwordEncoder.encode(otp));
        challenge.setExpiresAt(now.plusMinutes(OTP_EXPIRY_MINUTES));
        challenge.setResendCount(oldResendCount + 1);
        challenge.setLastOtpSentAt(now);
        challenge.setStatus(OtpChallengeStatus.PENDING);
        otpChallengeRepository.save(challenge);

        try {
            otpEmailService.sendOtpEmail(challenge, otp);
        } catch (MailAuthenticationException ex) {
            challenge.setOtpHash(oldOtpHash);
            challenge.setExpiresAt(oldExpiresAt);
            challenge.setResendCount(oldResendCount);
            challenge.setLastOtpSentAt(oldLastSentAt);
            otpChallengeRepository.save(challenge);
            log.warn("SMTP authentication failed for OTP resend challenge {} email {}", challenge.getId(), challenge.getEmail(), ex);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_AUTH_FAILED",
                "Email authentication failed. Configure SMTP username and app password.");
        } catch (RuntimeException ex) {
            challenge.setOtpHash(oldOtpHash);
            challenge.setExpiresAt(oldExpiresAt);
            challenge.setResendCount(oldResendCount);
            challenge.setLastOtpSentAt(oldLastSentAt);
            otpChallengeRepository.save(challenge);
            log.warn("OTP resend delivery failed for challenge {} email {}", challenge.getId(), challenge.getEmail());
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "EMAIL_DELIVERY_FAILED", "Unable to deliver OTP email");
        }

        log.info("OTP resent for challenge {} email {}", challenge.getId(), challenge.getEmail());
        return toChallengeResponse(challenge, "OTP resent successfully");
    }

    private void verifyOtpOrThrow(OtpChallenge challenge, String otp) {
        validateChallengeActive(challenge);

        if (!passwordEncoder.matches(otp, challenge.getOtpHash())) {
            int attemptsUsed = challenge.getAttemptsUsed() + 1;
            challenge.setAttemptsUsed(attemptsUsed);
            if (attemptsUsed >= challenge.getMaxAttempts()) {
                challenge.setStatus(OtpChallengeStatus.LOCKED);
                otpChallengeRepository.save(challenge);
                log.warn("OTP max attempts reached for challenge {} email {}", challenge.getId(), challenge.getEmail());
                throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_MAX_ATTEMPTS_EXCEEDED", "OTP attempts exceeded");
            }

            otpChallengeRepository.save(challenge);
            log.warn("OTP validation failed for challenge {} email {} attempt {}/{}",
                challenge.getId(), challenge.getEmail(), attemptsUsed, challenge.getMaxAttempts());
            throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_INVALID", "Invalid OTP");
        }
    }

    private void validateChallengeActive(OtpChallenge challenge) {
        if (challenge.getStatus() == OtpChallengeStatus.EXPIRED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_EXPIRED", "OTP expired");
        }
        if (challenge.getStatus() == OtpChallengeStatus.LOCKED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_MAX_ATTEMPTS_EXCEEDED", "OTP attempts exceeded");
        }
        if (challenge.getStatus() == OtpChallengeStatus.CONSUMED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_INVALID", "Invalid OTP");
        }
        if (challenge.getStatus() == OtpChallengeStatus.VERIFIED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_INVALID", "Invalid OTP");
        }
        if (challenge.getExpiresAt() != null && challenge.getExpiresAt().isBefore(LocalDateTime.now())) {
            challenge.setStatus(OtpChallengeStatus.EXPIRED);
            otpChallengeRepository.save(challenge);
            log.info("OTP expired for challenge {} email {}", challenge.getId(), challenge.getEmail());
            throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_EXPIRED", "OTP expired");
        }
    }

    private OtpChallenge loadChallenge(UUID challengeId, OtpPurpose purpose) {
        OtpChallenge challenge = otpChallengeRepository.findById(challengeId)
            .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "OTP_INVALID", "Invalid OTP challenge"));
        if (challenge.getPurpose() != purpose) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_INVALID", "Invalid OTP challenge");
        }
        validateChallengeActive(challenge);
        return challenge;
    }

    private void invalidatePendingChallenges(String email, OtpPurpose purpose, UUID keepChallengeId) {
        List<OtpChallenge> pendingChallenges = otpChallengeRepository.findByEmailAndPurposeAndStatus(
            email, purpose, OtpChallengeStatus.PENDING);
        for (OtpChallenge pendingChallenge : pendingChallenges) {
            if (!pendingChallenge.getId().equals(keepChallengeId)) {
                pendingChallenge.setStatus(OtpChallengeStatus.EXPIRED);
                otpChallengeRepository.save(pendingChallenge);
            }
        }
    }

    private void enforceRateLimit(String email, String ip, OtpPurpose purpose) {
        LocalDateTime windowStart = LocalDateTime.now().minusMinutes(EMAIL_RATE_LIMIT_WINDOW_MINUTES);
        if (otpChallengeRepository.countByEmailAndPurposeAndCreatedAtAfter(email, purpose, windowStart) >= EMAIL_RATE_LIMIT_MAX) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many OTP requests");
        }

        if (ip != null && !ip.isBlank()
            && otpChallengeRepository.countByIpAndCreatedAtAfter(ip, windowStart) >= IP_RATE_LIMIT_MAX) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many OTP requests");
        }
    }

    private OtpChallengeResponse toChallengeResponse(OtpChallenge challenge, String message) {
        return OtpChallengeResponse.builder()
            .challengeId(challenge.getId())
            .maskedEmail(maskEmail(challenge.getEmail()))
            .message(message)
            .build();
    }

    private AuthResponse buildAuthResponse(User user) {
        return AuthResponse.builder()
            .token(jwtUtil.generateToken(user.getEmail()))
            .user(mapper.toSellerResponse(user))
            .build();
    }

    private ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "AUTH_INVALID_CREDENTIALS", "Invalid email or password");
    }

    private String generateOtp() {
        return String.format("%0" + OTP_LENGTH + "d", secureRandom.nextInt(1_000_000));
    }

    private String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private String maskEmail(String email) {
        int atIndex = email.indexOf('@');
        if (atIndex <= 0) {
            return email;
        }

        String localPart = email.substring(0, atIndex);
        String domain = email.substring(atIndex);
        if (localPart.length() == 1) {
            return localPart.charAt(0) + "***" + domain;
        }
        return localPart.charAt(0) + "***" + domain;
    }

    private String computeInitials(String name) {
        if (name == null || name.isBlank()) {
            return "?";
        }

        String[] parts = name.trim().split("\\s+");
        return Arrays.stream(parts)
            .filter(p -> !p.isEmpty())
            .limit(2)
            .map(p -> String.valueOf(p.charAt(0)).toUpperCase(Locale.ROOT))
            .collect(Collectors.joining());
    }
}
