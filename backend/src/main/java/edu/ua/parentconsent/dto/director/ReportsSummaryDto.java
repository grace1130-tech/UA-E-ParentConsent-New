package edu.ua.parentconsent.dto.director;

import edu.ua.parentconsent.dto.consent.FormResponseSummaryDto;

import java.util.List;

public record ReportsSummaryDto(
        long totalForms,
        long approvedForParentsForms,
        long totalAssignedSlips,
        long submittedResponses,
        long pendingResponses,
        long allowedCount,
        long notAllowedCount,
        double completionRatePercent,
        List<FormResponseSummaryDto> formSummaries
) {
}
