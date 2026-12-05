package edu.ua.parentconsent.dto.consent;

import edu.ua.parentconsent.entity.enums.ParentDecision;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ParentConsentSubmitRequest(
        @NotNull(message = "Parent/guardian consent decision (ALLOWED or NOT_ALLOWED) is required")
        ParentDecision decision,

        @NotBlank(message = "Parent/guardian printed name is required")
        @Size(max = 150, message = "Parent/guardian printed name must not exceed 150 characters")
        String parentPrintedName,

        @NotBlank(message = "Parent/guardian electronic signature is required")
        String signatureDataUrl,

        @NotNull(message = "Attestation confirmation is required")
        Boolean attestationAccepted
) {
}
