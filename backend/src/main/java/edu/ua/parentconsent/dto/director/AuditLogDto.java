package edu.ua.parentconsent.dto.director;

import edu.ua.parentconsent.entity.enums.AuditActionType;
import edu.ua.parentconsent.entity.enums.UserRole;

import java.time.Instant;

public record AuditLogDto(
        Long id,
        String actorEmail,
        UserRole actorRole,
        AuditActionType actionType,
        String targetEntity,
        Long targetId,
        String details,
        String ipAddress,
        Instant createdAt
) {
}
