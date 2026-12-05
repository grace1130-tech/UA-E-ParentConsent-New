package edu.ua.parentconsent.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record StudentRegisterRequest(
        @NotBlank(message = "Student number is required")
        @Size(max = 40, message = "Student number is too long")
        String studentNumber,

        @NotBlank(message = "Official university email is required")
        @Email(message = "Please enter a valid email address")
        @Size(max = 150, message = "Email is too long")
        String email,

        @NotBlank(message = "Full name is required")
        @Size(max = 150, message = "Full name is too long")
        String fullName,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 100, message = "Password must be 8 to 100 characters")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                message = "Password must include uppercase, lowercase, and a number"
        )
        String password
) {
}
