package edu.ua.parentconsent.dto.consent;

public record AssignedStudentDto(
        Long studentId,
        String studentNumber,
        String fullName,
        String departmentCollege,
        Long sectionId,
        String yearLevel,
        String sectionName
) {
}
