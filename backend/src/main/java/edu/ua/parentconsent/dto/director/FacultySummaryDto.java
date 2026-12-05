package edu.ua.parentconsent.dto.director;

import edu.ua.parentconsent.entity.enums.AccountStatus;

import java.time.Instant;

public record FacultySummaryDto(
        Long facultyId,
        Long userId,
        String fullName,
        String email,
        String employeeId,
        String departmentCollege,
        String designation,
        AccountStatus accountStatus,
        boolean emailVerified,
        Instant createdAt
) {
}
