package edu.ua.parentconsent.dto.consent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DirectorNoteRequest(
        @NotBlank(message = "Director electronic signature is required")
        String signatureDataUrl,

        @Size(max = 1000)
        String comments
) {
}
