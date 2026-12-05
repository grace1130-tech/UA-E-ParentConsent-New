package edu.ua.parentconsent.dto.director;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateStudentRecordRequest(
        @NotBlank(message = "Student number is required")
        @Size(max = 40)
        String studentNumber,

        @NotBlank(message = "Official university email is required")
        @Email(message = "Please enter a valid email address")
        @Size(max = 150)
        String officialEmail,

        @NotBlank(message = "First name is required")
        @Size(max = 80)
        String firstName,

        @Size(max = 80)
        String middleName,

        @NotBlank(message = "Last name is required")
        @Size(max = 80)
        String lastName,

        @NotNull(message = "Section ID is required")
        Long sectionId,

        @NotBlank(message = "Department/College is required")
        @Size(max = 120)
        String departmentCollege
) {
}
