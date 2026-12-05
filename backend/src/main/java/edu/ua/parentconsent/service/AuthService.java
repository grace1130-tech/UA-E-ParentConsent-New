package edu.ua.parentconsent.service;

import edu.ua.parentconsent.config.AppProperties;
import edu.ua.parentconsent.dto.auth.AuthResponse;
import edu.ua.parentconsent.dto.auth.ForgotPasswordRequest;
import edu.ua.parentconsent.dto.auth.LoginRequest;
import edu.ua.parentconsent.dto.auth.MessageResponse;
import edu.ua.parentconsent.dto.auth.ResendOtpRequest;
import edu.ua.parentconsent.dto.auth.ResetPasswordRequest;
import edu.ua.parentconsent.dto.auth.StudentRegisterRequest;
import edu.ua.parentconsent.dto.auth.UserSummaryDto;
import edu.ua.parentconsent.dto.auth.VerifyOtpRequest;
import edu.ua.parentconsent.entity.Student;
import edu.ua.parentconsent.entity.User;
import edu.ua.parentconsent.entity.enums.AccountStatus;
import edu.ua.parentconsent.entity.enums.AuditActionType;
import edu.ua.parentconsent.entity.enums.UserRole;
import edu.ua.parentconsent.entity.enums.VerificationPurpose;
import edu.ua.parentconsent.exception.ApiException;
import edu.ua.parentconsent.repository.FacultyRepository;
import edu.ua.parentconsent.repository.StudentRepository;
import edu.ua.parentconsent.repository.UserRepository;
import edu.ua.parentconsent.security.CustomUserPrincipal;
import edu.ua.parentconsent.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

/**
 * Handles student registration, OTP email verification, login, logout,
 * login lockout protection, and verified-email password reset.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final FacultyRepository facultyRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationService emailVerificationService;
    private final JwtService jwtService;
    private final AuditLogService auditLogService;
    private final AppProperties appProperties;

    public AuthService(
            UserRepository userRepository,
            StudentRepository studentRepository,
            FacultyRepository facultyRepository,
            PasswordEncoder passwordEncoder,
            EmailVerificationService emailVerificationService,
            JwtService jwtService,
            AuditLogService auditLogService,
            AppProperties appProperties
    ) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.facultyRepository = facultyRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailVerificationService = emailVerificationService;
        this.jwtService = jwtService;
        this.auditLogService = auditLogService;
        this.appProperties = appProperties;
    }

    @Transactional
    public MessageResponse registerStudent(StudentRegisterRequest request, String ipAddress) {
        String normalizedEmail = normalizeEmail(request.email());
        validateUniversityEmail(normalizedEmail);

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }

        Student studentRecord = studentRepository.findByStudentNumberIgnoreCase(request.studentNumber().trim())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        "Student number was not found in authorized university records."
                ));

        if (!studentRecord.isAuthorizedRecord()) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "This student record is not authorized for registration."
            );
        }
        if (studentRecord.getUser() != null) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "This student number is already registered to an account."
            );
        }
        if (!studentRecord.getOfficialEmail().equalsIgnoreCase(normalizedEmail)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "The email address does not match the official student record."
            );
        }

        User user = new User(
                request.fullName().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                UserRole.STUDENT
        );
        user.setEmailVerified(false);
        user.setAccountStatus(AccountStatus.PENDING_VERIFICATION);
        user = userRepository.save(user);

        studentRecord.setUser(user);
        studentRepository.save(studentRecord);

        emailVerificationService.issueAndSendOtp(user, VerificationPurpose.REGISTRATION, false, ipAddress);
        auditLogService.recordForUser(
                user,
                AuditActionType.ACCOUNT_CREATED,
                "User",
                user.getId(),
                "Student registered and pending email OTP verification",
                ipAddress
        );

        return new MessageResponse("Registration submitted. Please check your official university email for the 6-digit verification code.");
    }

    @Transactional(noRollbackFor = ApiException.class)
    public MessageResponse verifyEmail(VerifyOtpRequest request, String ipAddress) {
        String normalizedEmail = normalizeEmail(request.email());
        User user = emailVerificationService.verifyOtp(normalizedEmail, request.otp(), request.purpose(), ipAddress);

        if (request.purpose() == VerificationPurpose.REGISTRATION) {
            user.setEmailVerified(true);
            if (satisfiesUniversityAuthorization(user)) {
                user.setAccountStatus(AccountStatus.ACTIVE);
            } else {
                user.setAccountStatus(AccountStatus.PENDING_APPROVAL);
            }
            userRepository.save(user);
            return new MessageResponse(
                    user.getAccountStatus() == AccountStatus.ACTIVE
                            ? "Email verified successfully. Your account is now active and you may log in."
                            : "Email verified. Your account is awaiting university authorization."
            );
        }

        return new MessageResponse("Verification code confirmed.");
    }

    @Transactional
    public MessageResponse resendOtp(ResendOtpRequest request, String ipAddress) {
        String normalizedEmail = normalizeEmail(request.email());
        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "No account found for this email address."));

        if (request.purpose() == VerificationPurpose.REGISTRATION && user.isEmailVerified()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This email address is already verified.");
        }
        if (request.purpose() == VerificationPurpose.PASSWORD_RESET && !user.isEmailVerified()) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Only verified email accounts can request a password reset code."
            );
        }

        emailVerificationService.issueAndSendOtp(user, request.purpose(), true, ipAddress);
        return new MessageResponse("A new verification code has been sent to your email.");
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthResponse login(LoginRequest request, String ipAddress) {
        String normalizedEmail = normalizeEmail(request.email());
        Optional<User> userOpt = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (userOpt.isEmpty()) {
            auditLogService.record(
                    null,
                    normalizedEmail,
                    null,
                    AuditActionType.LOGIN_FAILED,
                    "User",
                    null,
                    "Login attempted for unknown email",
                    ipAddress
            );
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid university email or password.");
        }

        User user = userOpt.get();
        Instant now = Instant.now();

        if (user.getAccountStatus() == AccountStatus.SUSPENDED) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Your account has been suspended. Please contact the SDO Director.");
        }
        if (user.getAccountStatus() == AccountStatus.LOCKED
                || (user.getLockedUntil() != null && now.isBefore(user.getLockedUntil()))) {
            throw new ApiException(
                    HttpStatus.LOCKED,
                    "Account temporarily locked due to multiple failed login attempts. Please try again later."
            );
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            int nextFailedAttempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(nextFailedAttempts);
            if (nextFailedAttempts >= appProperties.getSecurity().getMaxLoginAttempts()) {
                user.setLockedUntil(now.plusSeconds(appProperties.getSecurity().getLoginLockMinutes() * 60L));
            }
            userRepository.save(user);

            auditLogService.recordForUser(
                    user,
                    AuditActionType.LOGIN_FAILED,
                    "User",
                    user.getId(),
                    "Invalid password attempt #" + nextFailedAttempts,
                    ipAddress
            );
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid university email or password.");
        }

        if (!user.isEmailVerified()) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Email verification is required before logging in."
            );
        }

        if (user.getAccountStatus() != AccountStatus.ACTIVE || !satisfiesUniversityAuthorization(user)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Your account is not authorized or active yet."
            );
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        CustomUserPrincipal principal = new CustomUserPrincipal(user);
        String token = jwtService.generateToken(principal);

        auditLogService.recordForUser(
                user,
                AuditActionType.LOGIN_SUCCESS,
                "User",
                user.getId(),
                "Successful login as " + user.getRole().name(),
                ipAddress
        );

        return new AuthResponse(
                token,
                "Bearer",
                appProperties.getJwt().getExpirationMs(),
                resolveDashboardPath(user.getRole()),
                toUserSummary(user)
        );
    }

    @Transactional
    public MessageResponse logout(CustomUserPrincipal principal, String ipAddress) {
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User account not found."));
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);

        auditLogService.recordForUser(
                user,
                AuditActionType.LOGOUT,
                "User",
                user.getId(),
                "User logged out and active tokens invalidated",
                ipAddress
        );
        return new MessageResponse("Logged out successfully.");
    }

    @Transactional
    public MessageResponse forgotPassword(ForgotPasswordRequest request, String ipAddress) {
        String normalizedEmail = normalizeEmail(request.email());
        Optional<User> userOpt = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            if (user.isEmailVerified() && user.getAccountStatus() != AccountStatus.SUSPENDED) {
                emailVerificationService.issueAndSendOtp(user, VerificationPurpose.PASSWORD_RESET, true, ipAddress);
            }
        }
        return new MessageResponse("If a verified account exists for this email, a password reset code has been sent.");
    }

    @Transactional(noRollbackFor = ApiException.class)
    public MessageResponse resetPassword(ResetPasswordRequest request, String ipAddress) {
        String normalizedEmail = normalizeEmail(request.email());
        User user = emailVerificationService.verifyOtp(
                normalizedEmail,
                request.otp(),
                VerificationPurpose.PASSWORD_RESET,
                ipAddress
        );

        if (!user.isEmailVerified()) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Email must be verified before resetting your password."
            );
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);

        auditLogService.recordForUser(
                user,
                AuditActionType.PASSWORD_RESET,
                "User",
                user.getId(),
                "Password reset completed via verified email OTP",
                ipAddress
        );

        return new MessageResponse("Password reset successful. Please log in with your new password.");
    }

    @Transactional(readOnly = true)
    public UserSummaryDto getCurrentUser(CustomUserPrincipal principal) {
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User account not found."));
        return toUserSummary(user);
    }

    public UserSummaryDto toUserSummary(User user) {
        return new UserSummaryDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getAccountStatus(),
                user.isEmailVerified(),
                user.getCreatedAt()
        );
    }

    public void validateUniversityEmail(String email) {
        String domain = appProperties.getSecurity().getUniversityEmailDomain().trim().toLowerCase();
        if (!email.toLowerCase().endsWith("@" + domain)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Please use an official University of the Assumption email (@" + domain + ")."
            );
        }
    }

    private boolean satisfiesUniversityAuthorization(User user) {
        return switch (user.getRole()) {
            case DIRECTOR, PRESIDENT -> true; // Only provisioned via authorized IT bootstrap
            case FACULTY -> facultyRepository.findByUserId(user.getId()).isPresent();
            case STUDENT -> studentRepository.findByUserId(user.getId())
                    .map(Student::isAuthorizedRecord)
                    .orElse(false);
        };
    }

    private String resolveDashboardPath(UserRole role) {
        return switch (role) {
            case DIRECTOR -> "/director";
            case PRESIDENT -> "/president";
            case FACULTY -> "/faculty";
            case STUDENT -> "/student";
        };
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }
}
