package edu.ua.parentconsent.dto.consent;

public record StudentConsentItemDto(
        ConsentFormDto form,
        StudentSignatureDto studentSignature,
        ParentConsentResponseDto parentResponse
) {
}
