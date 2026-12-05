package edu.ua.parentconsent.dto.auth;

import edu.ua.parentconsent.entity.enums.AccountStatus;
import edu.ua.parentconsent.entity.enums.UserRole;

import java.time.Instant;

public record UserSummaryDto(
        Long id,
        String fullName,
        String email,
        UserRole role,
        AccountStatus accountStatus,
        boolean emailVerified,
        Instant createdAt
) {
}
