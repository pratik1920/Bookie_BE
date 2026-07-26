package com.bookswap.service;

import com.bookswap.entity.OtpChallenge;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class OtpEmailService {

    private final JavaMailSender mailSender;

    @Value("${bookswap.app-name:BookSwap}")
    private String appName;

    @Value("${bookswap.mail.from:${spring.mail.username:}}")
    private String fromAddress;

    public void sendOtpEmail(OtpChallenge challenge, String otp) {
        String purposeLabel = challenge.getPurpose().name().toLowerCase();
        String subject = appName + " " + purposeLabel + " OTP";
        String body = String.join("\n",
            "Hi,",
            "",
            "Your " + appName + " " + purposeLabel + " code is: " + otp,
            "It expires in 5 minutes.",
            "",
            "If you did not request this, you can ignore this email."
        );

        SimpleMailMessage message = new SimpleMailMessage();
        if (fromAddress != null && !fromAddress.isBlank()) {
            message.setFrom(fromAddress);
        }
        message.setTo(challenge.getEmail());
        message.setSubject(subject);
        message.setText(body);

        try {
            mailSender.send(message);
            log.info("Sent OTP email to {} for {} challenge {}", challenge.getEmail(), purposeLabel, challenge.getId());
        } catch (MailException ex) {
            log.warn("Failed to send OTP email to {} for challenge {}", challenge.getEmail(), challenge.getId(), ex);
            throw ex;
        }
    }
}
