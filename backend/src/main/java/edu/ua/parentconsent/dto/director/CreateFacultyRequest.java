package edu.ua.parentconsent.dto.director;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateFacultyRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 150)
        String fullName,

        @NotBlank(message = "Official university email is required")
        @Email(message = "Please enter a valid email address")
        @Size(max = 150)
        String email,

        @NotBlank(message = "Employee ID is required")
        @Size(max = 40)
        String employeeId,

        @NotBlank(message = "Department or college is required")
        @Size(max = 120)
        String departmentCollege,

        @Size(max = 100)
        String designation,

        @NotBlank(message = "Temporary password is required")
        @Size(min = 8, max = 100, message = "Password must be 8 to 100 characters")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).+$",
                message = "Password must include uppercase, lowercase, and a number"
        )
        String initialPassword
) {
}
