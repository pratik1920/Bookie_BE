package com.bookswap.repository;

import com.bookswap.entity.OtpChallenge;
import com.bookswap.enums.OtpChallengeStatus;
import com.bookswap.enums.OtpPurpose;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, UUID> {

    Optional<OtpChallenge> findByIdAndStatus(UUID id, OtpChallengeStatus status);

    Optional<OtpChallenge> findTopByEmailAndPurposeAndStatusOrderByCreatedAtDesc(
        String email, OtpPurpose purpose, OtpChallengeStatus status);

    List<OtpChallenge> findByEmailAndPurposeAndStatus(String email, OtpPurpose purpose, OtpChallengeStatus status);

    long countByEmailAndPurposeAndCreatedAtAfter(String email, OtpPurpose purpose, LocalDateTime createdAtAfter);

    long countByIpAndCreatedAtAfter(String ip, LocalDateTime createdAtAfter);
}
