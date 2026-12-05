package edu.ua.parentconsent.dto.director;

import edu.ua.parentconsent.entity.enums.AccountStatus;

public record StudentRecordDto(
        Long studentId,
        Long userId,
        String studentNumber,
        String officialEmail,
        String fullName,
        String departmentCollege,
        Long sectionId,
        String yearLevel,
        String sectionName,
        boolean authorizedRecord,
        boolean accountClaimed,
        boolean emailVerified,
        AccountStatus accountStatus
) {
}
