package com.bookswap.seeder;

import com.bookswap.entity.User;
import com.bookswap.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class LegacyEmailVerificationBackfill implements CommandLineRunner {

    private final UserRepository userRepository;

    @Override
    @Transactional
    public void run(String... args) {
        List<User> usersToBackfill = userRepository.findByEmailVerifiedFalse();
        if (usersToBackfill.isEmpty()) {
            return;
        }

        for (User user : usersToBackfill) {
            user.setEmailVerified(true);
            if (user.getEmailVerifiedAt() == null) {
                user.setEmailVerifiedAt(user.getCreatedAt() != null ? user.getCreatedAt() : LocalDateTime.now());
            }
        }

        userRepository.saveAll(usersToBackfill);
        log.info("Backfilled email verification for {} legacy users.", usersToBackfill.size());
    }
}
