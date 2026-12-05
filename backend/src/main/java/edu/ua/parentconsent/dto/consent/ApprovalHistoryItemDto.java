package edu.ua.parentconsent.dto.consent;

import edu.ua.parentconsent.entity.enums.ApprovalAction;
import edu.ua.parentconsent.entity.enums.UserRole;

import java.time.Instant;

public record ApprovalHistoryItemDto(
        Long id,
        String actorName,
        UserRole actorRole,
        ApprovalAction action,
        String comments,
        Instant actedAt,
        boolean hasSignature
) {
}
