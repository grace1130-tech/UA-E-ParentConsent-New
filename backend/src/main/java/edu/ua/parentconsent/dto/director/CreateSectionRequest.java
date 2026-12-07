package edu.ua.parentconsent.dto.director;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateSectionRequest(
        @NotBlank(message = "Department/College is required")
        @Size(max = 120)
        String departmentCollege,

        @NotBlank(message = "Program is required")
        @Size(max = 120)
        String program,

        @NotBlank(message = "Year level is required")
        @Size(max = 30)
        String yearLevel,

        @NotBlank(message = "Section name is required")
        @Size(max = 50)
        String sectionName,

        @NotBlank(message = "Academic year is required")
        @Size(max = 20)
        String academicYear
) {
}
