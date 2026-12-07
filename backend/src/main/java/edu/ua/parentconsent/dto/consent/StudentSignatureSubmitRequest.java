package edu.ua.parentconsent.dto.consent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record StudentSignatureSubmitRequest(
        @NotBlank(message = "Student electronic signature is required")
        String signatureDataUrl,

        @NotNull(message = "Activity acknowledgment confirmation is required")
        Boolean acknowledgmentAccepted
) {
}
