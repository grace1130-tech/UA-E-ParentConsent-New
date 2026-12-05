package edu.ua.parentconsent.dto.consent;

import edu.ua.parentconsent.entity.enums.ParentDecision;

import java.time.Instant;

public record ParentConsentResponseDto(
        Long responseId,
        Long consentFormId,
        String controlNumber,
        String activityTitle,
        Long studentId,
        String studentNumber,
        String studentName,
        String sectionLabel,
        String departmentCollege,
        ParentDecision decision,
        String parentPrintedName,
        String signatureDataUrl,
        boolean attestationAccepted,
        Instant submittedAt
) {
}
