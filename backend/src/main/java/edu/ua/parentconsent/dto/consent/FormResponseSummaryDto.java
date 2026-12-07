package edu.ua.parentconsent.dto.consent;

import edu.ua.parentconsent.entity.enums.ConsentFormStatus;

import java.time.LocalDate;
import java.util.List;

public record FormResponseSummaryDto(
        Long formId,
        String controlNumber,
        String activityTitle,
        LocalDate activityDate,
        String departmentCollege,
        ConsentFormStatus status,
        int totalAssigned,
        int submittedCount,
        int pendingCount,
        int allowedCount,
        int notAllowedCount,
        List<StudentResponseStatusDto> responses
) {
}
