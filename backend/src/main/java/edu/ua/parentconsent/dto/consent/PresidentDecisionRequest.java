package edu.ua.parentconsent.dto.consent;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PresidentDecisionRequest(
        @NotNull(message = "Approval decision is required")
        Boolean approved,

        @Size(max = 200)
        String signerName,

        @Size(max = 2000)
        String comments,

        String signatureDataUrl
) {
}
