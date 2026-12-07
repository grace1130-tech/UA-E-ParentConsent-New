package edu.ua.parentconsent.service;

import edu.ua.parentconsent.config.AppProperties;
import edu.ua.parentconsent.entity.EmailVerification;
import edu.ua.parentconsent.entity.User;
import edu.ua.parentconsent.entity.enums.AuditActionType;
import edu.ua.parentconsent.entity.enums.VerificationPurpose;
import edu.ua.parentconsent.exception.ApiException;
import edu.ua.parentconsent.repository.EmailVerificationRepository;
import edu.ua.parentconsent.util.OtpHashUtil;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Manages OTP issuance, resend cooldown, expiration, attempt limits, and verification.
 */
@Service
public class EmailVerificationService {

    private final EmailVerificationRepository emailVerificationRepository;
    private final OtpHashUtil otpHashUtil;
    private final EmailService emailService;
    private final AuditLogService auditLogService;
    private final AppProperties appProperties;

    public EmailVerificationService(
            EmailVerificationRepository emailVerificationRepository,
            OtpHashUtil otpHashUtil,
            EmailService emailService,
            AuditLogService auditLogService,
            AppProperties appProperties
    ) {
        this.emailVerificationRepository = emailVerificationRepository;
        this.otpHashUtil = otpHashUtil;
        this.emailService = emailService;
        this.auditLogService = auditLogService;
        this.appProperties = appProperties;
    }

    @Transactional
    public void issueAndSendOtp(User user, VerificationPurpose purpose, boolean enforceCooldown, String ipAddress) {
        Instant now = Instant.now();
        if (enforceCooldown) {
            Optional<EmailVerification> latest = emailVerificationRepository
                    .findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(user.getEmail(), purpose);
            if (latest.isPresent()) {
                long cooldownSeconds = appProperties.getOtp().getResendCooldownSeconds();
                Instant nextAllowed = latest.get().getLastSentAt().plusSeconds(cooldownSeconds);
                if (now.isBefore(nextAllowed)) {
                    long remaining = Math.max(1, Duration.between(now, nextAllowed).getSeconds());
                    throw new ApiException(
                            HttpStatus.TOO_MANY_REQUESTS,
                            "Please wait " + remaining + " seconds before requesting a new verification code."
                    );
                }
            }
        }

        emailVerificationRepository.invalidateActiveOtps(user.getEmail(), purpose);

        String otpCode = otpHashUtil.generateSixDigitOtp();
        String otpHash = otpHashUtil.hashOtp(user.getEmail(), purpose, otpCode);
        Instant expiresAt = now.plusSeconds(appProperties.getOtp().getExpirationMinutes() * 60L);

        EmailVerification verification = new EmailVerification(
                user,
                user.getEmail().toLowerCase(),
                purpose,
                otpHash,
                expiresAt,
                appProperties.getOtp().getMaxAttempts(),
                now
        );
        emailVerificationRepository.save(verification);

        emailService.sendOtpEmail(user.getEmail(), user.getFullName(), otpCode, purpose);
        auditLogService.recordForUser(
                user,
                AuditActionType.OTP_SENT,
                "EmailVerification",
                verification.getId(),
                "OTP issued for " + purpose.name(),
                ipAddress
        );
    }

    @Transactional(noRollbackFor = ApiException.class)
    public User verifyOtp(String email, String otpCode, VerificationPurpose purpose, String ipAddress) {
        EmailVerification verification = emailVerificationRepository
                .findTopByEmailIgnoreCaseAndPurposeAndInvalidatedFalseAndUsedFalseOrderByCreatedAtDesc(email, purpose)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "No active verification code found. Please request a new code."
                ));

        Instant now = Instant.now();
        if (now.isAfter(verification.getExpiresAt())) {
            verification.setInvalidated(true);
            emailVerificationRepository.save(verification);
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Verification code has expired. Please request a new code."
            );
        }

        if (verification.getAttemptCount() >= verification.getMaxAttempts()) {
            verification.setInvalidated(true);
            emailVerificationRepository.save(verification);
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Maximum verification attempts exceeded. Please request a new code."
            );
        }

        if (!otpHashUtil.matches(email, purpose, otpCode, verification.getOtpHash())) {
            int nextAttempts = verification.getAttemptCount() + 1;
            verification.setAttemptCount(nextAttempts);
            if (nextAttempts >= verification.getMaxAttempts()) {
                verification.setInvalidated(true);
            }
            emailVerificationRepository.save(verification);
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    nextAttempts >= verification.getMaxAttempts()
                            ? "Incorrect verification code. Maximum attempts reached; please request a new code."
                            : "Incorrect verification code. Please try again."
            );
        }

        verification.setUsed(true);
        emailVerificationRepository.save(verification);

        User user = verification.getUser();
        auditLogService.recordForUser(
                user,
                AuditActionType.EMAIL_VERIFIED,
                "EmailVerification",
                verification.getId(),
                "OTP verified for " + purpose.name(),
                ipAddress
        );
        return user;
    }
}
