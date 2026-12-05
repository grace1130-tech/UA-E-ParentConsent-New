package edu.ua.parentconsent.dto.consent;

import edu.ua.parentconsent.entity.enums.SignerRole;

import java.time.Instant;

public record SignatureViewDto(
        Long id,
        SignerRole signerRole,
        String signerPrintedName,
        String signatureDataUrl,
        Instant signedAt
) {
}
