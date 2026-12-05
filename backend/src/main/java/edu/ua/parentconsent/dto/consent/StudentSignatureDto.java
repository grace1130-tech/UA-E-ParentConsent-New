package edu.ua.parentconsent.dto.consent;

import java.time.Instant;

public record StudentSignatureDto(
        Long signatureRecordId,
        Long consentFormId,
        String controlNumber,
        Long studentId,
        String studentNumber,
        String studentName,
        String signatureDataUrl,
        boolean acknowledgmentAccepted,
        Instant signedAt
) {
}
