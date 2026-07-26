package com.bookswap.config;

import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessagePreparator;

import java.util.Properties;

@Configuration
@RequiredArgsConstructor
@Slf4j
public class MailConfiguration {

    @Value("${spring.mail.host:}")
    private String host;

    @Value("${spring.mail.port:587}")
    private int port;

    @Value("${spring.mail.username:}")
    private String username;

    @Value("${spring.mail.password:}")
    private String password;

    @Value("${spring.mail.properties.mail.smtp.connectiontimeout:5000}")
    private int connectionTimeoutMs;

    @Value("${spring.mail.properties.mail.smtp.timeout:5000}")
    private int readTimeoutMs;

    @Value("${spring.mail.properties.mail.smtp.writetimeout:5000}")
    private int writeTimeoutMs;

    @Value("${spring.mail.properties.mail.smtp.starttls.enable:true}")
    private boolean startTlsEnabled;

    @Value("${spring.mail.properties.mail.smtp.starttls.required:true}")
    private boolean startTlsRequired;

    @Value("${spring.mail.properties.mail.smtp.ssl.enable:false}")
    private boolean sslEnabled;

    @Value("${spring.mail.properties.mail.smtp.ssl.trust:smtp.gmail.com}")
    private String sslTrustHost;

    @Value("${spring.mail.properties.mail.smtp.ssl.protocols:TLSv1.2}")
    private String sslProtocols;

    @Value("${spring.mail.properties.mail.smtp.quitwait:false}")
    private boolean quitWait;

    @Bean
    public JavaMailSender javaMailSender() {
        String configuredHost = normalize(host);
        String configuredUsername = normalize(username);
        String configuredPassword = normalize(password);

        if (isSmtpConfigured(configuredHost, configuredUsername, configuredPassword)) {
            JavaMailSenderImpl sender = new JavaMailSenderImpl();
            sender.setHost(configuredHost);
            sender.setPort(port);
            sender.setUsername(configuredUsername);
            sender.setPassword(sanitizePassword(configuredHost, configuredPassword));
            sender.setProtocol("smtp");
            Properties props = sender.getJavaMailProperties();
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.starttls.enable", String.valueOf(startTlsEnabled));
            props.put("mail.smtp.starttls.required", String.valueOf(startTlsRequired));
            props.put("mail.smtp.ssl.enable", String.valueOf(sslEnabled));
            props.put("mail.smtp.ssl.trust", sslTrustHost);
            props.put("mail.smtp.ssl.protocols", sslProtocols);
            props.put("mail.smtp.quitwait", String.valueOf(quitWait));
            props.put("mail.smtp.connectiontimeout", String.valueOf(connectionTimeoutMs));
            props.put("mail.smtp.timeout", String.valueOf(readTimeoutMs));
            props.put("mail.smtp.writetimeout", String.valueOf(writeTimeoutMs));
            return sender;
        }

        log.error("SMTP is not fully configured; OTP email requests will fail.");
        return new FailingMailSender();
    }

    private boolean isSmtpConfigured(String configuredHost, String configuredUsername, String configuredPassword) {
        return configuredHost != null && !configuredHost.isBlank()
            && configuredUsername != null && !configuredUsername.isBlank()
            && configuredPassword != null && !configuredPassword.isBlank()
            && !looksLikePlaceholder(configuredPassword);
    }

    private String normalize(String value) {
        return value == null ? null : value.trim();
    }

    private boolean looksLikePlaceholder(String value) {
        String normalized = value.toLowerCase();
        return normalized.contains("replace_with")
            || normalized.contains("changeme")
            || normalized.contains("your_app_password")
            || normalized.contains("your-password");
    }

    private String sanitizePassword(String configuredHost, String configuredPassword) {
        if (configuredHost != null
            && configuredHost.equalsIgnoreCase("smtp.gmail.com")
            && configuredPassword.contains(" ")) {
            String collapsed = configuredPassword.replace(" ", "");
            if (collapsed.length() == 16) {
                log.info("Detected spaced Gmail app password; normalizing before SMTP authentication");
                return collapsed;
            }
        }
        return configuredPassword;
    }

    private static final class FailingMailSender implements JavaMailSender {

        private static final String MESSAGE =
            "SMTP is not configured. Set SMTP_HOST, SMTP_USERNAME, SMTP_PASSWORD. "
                + "For Gmail, use a 16-character App Password.";

        @Override
        public MimeMessage createMimeMessage() {
            return new MimeMessage(Session.getInstance(new Properties()));
        }

        @Override
        public MimeMessage createMimeMessage(java.io.InputStream contentStream) {
            try {
                return new MimeMessage(Session.getInstance(new Properties()), contentStream);
            } catch (MessagingException ex) {
                throw new IllegalStateException(ex);
            }
        }

        @Override
        public void send(MimeMessage mimeMessage) {
            throw new MailAuthenticationException(MESSAGE);
        }

        @Override
        public void send(MimeMessage... mimeMessages) {
            throw new MailAuthenticationException(MESSAGE);
        }

        @Override
        public void send(MimeMessagePreparator mimeMessagePreparator) {
            throw new MailAuthenticationException(MESSAGE);
        }

        @Override
        public void send(MimeMessagePreparator... mimeMessagePreparators) {
            throw new MailAuthenticationException(MESSAGE);
        }

        @Override
        public void send(SimpleMailMessage simpleMessage) {
            throw new MailAuthenticationException(MESSAGE);
        }

        @Override
        public void send(SimpleMailMessage... simpleMessages) {
            throw new MailAuthenticationException(MESSAGE);
        }
    }
}
