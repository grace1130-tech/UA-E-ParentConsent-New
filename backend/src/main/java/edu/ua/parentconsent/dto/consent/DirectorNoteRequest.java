package edu.ua.parentconsent.dto.consent;

import jakarta.validation.constraints.Size;

public record DirectorNoteRequest(
        Boolean approved,

        @Size(max = 200)
        String signerName,

        String signatureDataUrl,

        @Size(max = 2000)
        String comments
) {
}
