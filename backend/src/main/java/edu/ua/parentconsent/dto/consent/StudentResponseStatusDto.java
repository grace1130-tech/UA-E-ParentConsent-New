package edu.ua.parentconsent.dto.consent;

import edu.ua.parentconsent.entity.enums.ParentDecision;

import java.time.Instant;

public record StudentResponseStatusDto(
        Long studentId,
        String studentNumber,
        String studentName,
        String sectionLabel,
        String departmentCollege,
        boolean studentSigned,
        Instant studentSignedAt,
        boolean submitted,
        ParentDecision decision,
        String parentPrintedName,
        Instant submittedAt
) {
}
