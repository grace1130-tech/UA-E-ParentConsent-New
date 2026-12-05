package edu.ua.parentconsent.dto.consent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record ConsentFormRequest(
        @NotBlank(message = "Adviser name is required")
        @Size(max = 150)
        String adviserName,

        @NotBlank(message = "Faculty-in-Charge is required")
        @Size(max = 150)
        String facultyInCharge,

        @NotBlank(message = "Activity title is required")
        @Size(max = 200)
        String activityTitle,

        @NotBlank(message = "Activity description is required")
        @Size(max = 4000)
        String activityDescription,

        @NotNull(message = "Activity date is required")
        LocalDate activityDate,

        @NotBlank(message = "Activity time is required")
        @Size(max = 80)
        String activityTime,

        @NotBlank(message = "Attire is required")
        @Size(max = 120)
        String attire,

        @NotBlank(message = "Venue is required")
        @Size(max = 200)
        String venue,

        @NotBlank(message = "Department/College is required")
        @Size(max = 120)
        String departmentCollege,

        List<Long> studentIds,
        List<Long> sectionIds
) {
}
