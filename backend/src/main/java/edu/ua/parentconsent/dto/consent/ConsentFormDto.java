package edu.ua.parentconsent.dto.consent;

import edu.ua.parentconsent.entity.enums.ConsentFormStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ConsentFormDto(
        Long id,
        String controlNumber,
        ConsentFormStatus status,
        String adviserName,
        String facultyInCharge,
        String createdByFacultyName,
        String activityTitle,
        String activityDescription,
        LocalDate activityDate,
        String activityTime,
        String attire,
        String venue,
        String departmentCollege,
        Instant submittedAt,
        Instant presidentDecidedAt,
        Instant directorNotedAt,
        Instant createdAt,
        Instant updatedAt,
        String latestRejectionComment,
        List<AssignedStudentDto> assignedStudents,
        List<ApprovalHistoryItemDto> approvalHistory,
        SignatureViewDto facultySignature,
        SignatureViewDto presidentSignature,
        SignatureViewDto directorSignature
) {
}
