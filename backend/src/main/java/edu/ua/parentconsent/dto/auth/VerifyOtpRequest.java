package edu.ua.parentconsent.dto.auth;

import edu.ua.parentconsent.entity.enums.VerificationPurpose;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record VerifyOtpRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Please enter a valid email address")
        String email,

        @NotBlank(message = "OTP code is required")
        @Pattern(regexp = "^\\d{6}$", message = "OTP must be a 6-digit numeric code")
        String otp,

        @NotNull(message = "Verification purpose is required")
        VerificationPurpose purpose
) {
}
