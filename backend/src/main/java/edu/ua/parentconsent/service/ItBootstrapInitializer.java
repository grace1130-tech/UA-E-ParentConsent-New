package edu.ua.parentconsent.service;

import edu.ua.parentconsent.config.AppProperties;
import edu.ua.parentconsent.entity.User;
import edu.ua.parentconsent.entity.enums.AccountStatus;
import edu.ua.parentconsent.entity.enums.AuditActionType;
import edu.ua.parentconsent.entity.enums.UserRole;
import edu.ua.parentconsent.repository.UserRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provisions authorized Director and University President accounts when
 * IT_BOOTSTRAP_ENABLED=true and environment credentials are provided.
 * Director and President accounts cannot be created via public registration.
 */
@Component
public class ItBootstrapInitializer implements ApplicationRunner {

    private final AppProperties appProperties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;

    public ItBootstrapInitializer(
            AppProperties appProperties,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuditLogService auditLogService
    ) {
        this.appProperties = appProperties;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        AppProperties.Bootstrap bootstrap = appProperties.getBootstrap();
        if (!bootstrap.isEnabled()) {
            return;
        }

        provisionAccountIfMissing(
                bootstrap.getDirectorName(),
                bootstrap.getDirectorEmail(),
                bootstrap.getDirectorPassword(),
                UserRole.DIRECTOR
        );

        provisionAccountIfMissing(
                bootstrap.getPresidentName(),
                bootstrap.getPresidentEmail(),
                bootstrap.getPresidentPassword(),
                UserRole.PRESIDENT
        );
    }

    private void provisionAccountIfMissing(String fullName, String email, String rawPassword, UserRole role) {
        if (email == null || email.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            return;
        }
        String normalizedEmail = email.trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            return;
        }
        String resolvedName = (fullName == null || fullName.isBlank()) ? role.name() : fullName.trim();
        User user = new User(resolvedName, normalizedEmail, passwordEncoder.encode(rawPassword), role);
        user.setEmailVerified(true);
        user.setAccountStatus(AccountStatus.ACTIVE);
        user = userRepository.save(user);

        auditLogService.recordForUser(
                user,
                AuditActionType.ACCOUNT_CREATED,
                "User",
                user.getId(),
                "Authorized IT provisioning created " + role.name() + " account",
                "SYSTEM_BOOTSTRAP"
        );
    }
}
