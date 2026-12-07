package edu.ua.parentconsent.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.ua.parentconsent.config.AppProperties;
import edu.ua.parentconsent.entity.enums.VerificationPurpose;
import edu.ua.parentconsent.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Dispatches verification and password-reset OTP emails via SMTP (default)
 * or HTTPS transactional email APIs (Resend or Brevo) when configured.
 * Never logs or exposes OTP codes or API keys.
 */
@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public EmailService(
            JavaMailSender mailSender,
            AppProperties appProperties,
            ObjectMapper objectMapper
    ) {
        this.mailSender = mailSender;
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
    }

    public void sendOtpEmail(String recipientEmail, String recipientName, String otpCode, VerificationPurpose purpose) {
        int expirationMinutes = appProperties.getOtp().getExpirationMinutes();
        String subject = purpose == VerificationPurpose.REGISTRATION
                ? "UA E-ParentConsent - Email Verification Code"
                : "UA E-ParentConsent - Password Reset Verification Code";

        String actionText = purpose == VerificationPurpose.REGISTRATION
                ? "complete your account email verification"
                : "reset your account password";

        String body = """
                Hello %s,

                Use the one-time verification code below to %s in the University of the Assumption E-ParentConsent System:

                Verification Code: %s

                This code expires in %d minutes. For your security, do not share this code with anyone.
                If you did not request this code, please ignore this email or contact UA IT Support.

                University of the Assumption
                E-ParentConsent System
                """.formatted(recipientName, actionText, otpCode, expirationMinutes);

        String provider = appProperties.getMail().getProvider();
        String apiKey = appProperties.getMail().getApiKey();

        if ("resend".equalsIgnoreCase(provider) && apiKey != null && !apiKey.isBlank()) {
            sendViaResend(recipientEmail, subject, body, apiKey.trim());
            return;
        }

        if ("brevo".equalsIgnoreCase(provider) && apiKey != null && !apiKey.isBlank()) {
            sendViaBrevo(recipientEmail, recipientName, subject, body, apiKey.trim());
            return;
        }

        sendViaSmtp(recipientEmail, subject, body);
    }

    private void sendViaSmtp(String recipientEmail, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(appProperties.getMail().getFrom());
        message.setTo(recipientEmail);
        message.setSubject(subject);
        message.setText(body);

        try {
            mailSender.send(message);
        } catch (MailException ex) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to send verification email at this time. Please check SMTP configuration."
            );
        }
    }

    private void sendViaResend(String recipientEmail, String subject, String body, String apiKey) {
        try {
            String json = objectMapper.writeValueAsString(Map.of(
                    "from", appProperties.getMail().getFrom(),
                    "to", List.of(recipientEmail),
                    "subject", subject,
                    "text", body
            ));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.resend.com/emails"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ApiException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Unable to send verification email via Resend. Please check EMAIL_API_KEY and sender configuration."
                );
            }
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to reach transactional email service at this time."
            );
        }
    }

    private void sendViaBrevo(String recipientEmail, String recipientName, String subject, String body, String apiKey) {
        try {
            String json = objectMapper.writeValueAsString(Map.of(
                    "sender", Map.of("email", appProperties.getMail().getFrom(), "name", "UA E-ParentConsent"),
                    "to", List.of(Map.of("email", recipientEmail, "name", recipientName)),
                    "subject", subject,
                    "textContent", body
            ));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.brevo.com/v3/smtp/email"))
                    .timeout(Duration.ofSeconds(15))
                    .header("api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ApiException(
                        HttpStatus.SERVICE_UNAVAILABLE,
                        "Unable to send verification email via Brevo. Please check EMAIL_API_KEY and sender configuration."
                );
            }
        } catch (IOException | InterruptedException ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to reach transactional email service at this time."
            );
        }
    }
}
