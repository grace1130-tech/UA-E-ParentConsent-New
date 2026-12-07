package edu.ua.parentconsent.dto.auth;

import edu.ua.parentconsent.entity.enums.VerificationPurpose;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ResendOtpRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Please enter a valid email address")
        String email,

        @NotNull(message = "Verification purpose is required")
        VerificationPurpose purpose
) {
}
