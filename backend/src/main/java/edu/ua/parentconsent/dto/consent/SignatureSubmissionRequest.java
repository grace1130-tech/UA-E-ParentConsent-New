package edu.ua.parentconsent.dto.consent;

import jakarta.validation.constraints.NotBlank;

public record SignatureSubmissionRequest(
        @NotBlank(message = "Electronic signature is required")
        String signatureDataUrl
) {
}
