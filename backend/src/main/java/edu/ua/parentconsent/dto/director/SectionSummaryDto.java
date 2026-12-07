package edu.ua.parentconsent.dto.director;

public record SectionSummaryDto(
        Long id,
        String departmentCollege,
        String program,
        String yearLevel,
        String sectionName,
        String academicYear,
        boolean active
) {
}
