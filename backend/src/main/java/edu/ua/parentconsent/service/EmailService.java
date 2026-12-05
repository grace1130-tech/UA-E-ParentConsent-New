package edu.ua.parentconsent.service;

import edu.ua.parentconsent.config.AppProperties;
import edu.ua.parentconsent.entity.enums.VerificationPurpose;
import edu.ua.parentconsent.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Dispatches verification and password-reset OTP emails via JavaMailSender.
 * Never logs or exposes OTP codes.
 */
@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final AppProperties appProperties;

    public EmailService(JavaMailSender mailSender, AppProperties appProperties) {
        this.mailSender = mailSender;
        this.appProperties = appProperties;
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
}
