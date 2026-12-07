package edu.ua.parentconsent.controller;

import edu.ua.parentconsent.dto.consent.ConsentFormDto;
import edu.ua.parentconsent.dto.consent.DirectorNoteRequest;
import edu.ua.parentconsent.dto.director.AuditLogDto;
import edu.ua.parentconsent.dto.director.ReportsSummaryDto;
import edu.ua.parentconsent.entity.enums.AuditActionType;
import edu.ua.parentconsent.entity.enums.ConsentFormStatus;
import edu.ua.parentconsent.security.CustomUserPrincipal;
import edu.ua.parentconsent.service.ConsentFormWorkflowService;
import edu.ua.parentconsent.service.ConsentPdfService;
import edu.ua.parentconsent.service.ParentConsentService;
import edu.ua.parentconsent.util.ClientIpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Director (Student Discipline Office) endpoints for monitoring submitted forms
 * and providing the "Noted by" acknowledgment signature or rejection on Faculty-submitted forms.
 */
@RestController
@RequestMapping("/api/director/consent-forms")
@PreAuthorize("hasRole('DIRECTOR')")
public class DirectorConsentController {

    private final ConsentFormWorkflowService workflowService;
    private final ParentConsentService parentConsentService;
    private final ConsentPdfService consentPdfService;

    public DirectorConsentController(
            ConsentFormWorkflowService workflowService,
            ParentConsentService parentConsentService,
            ConsentPdfService consentPdfService
    ) {
        this.workflowService = workflowService;
        this.parentConsentService = parentConsentService;
        this.consentPdfService = consentPdfService;
    }

    @GetMapping
    public ResponseEntity<List<ConsentFormDto>> listForms(
            @RequestParam(required = false) ConsentFormStatus status
    ) {
        return ResponseEntity.ok(workflowService.getDirectorForms(status));
    }

    @GetMapping("/{formId}")
    public ResponseEntity<ConsentFormDto> getForm(@PathVariable Long formId) {
        return ResponseEntity.ok(workflowService.getDirectorFormById(formId));
    }

    @PostMapping("/{formId}/acknowledge")
    public ResponseEntity<ConsentFormDto> acknowledgeForm(
            @PathVariable Long formId,
            @Valid @RequestBody DirectorNoteRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(workflowService.acknowledgeFormAsDirector(
                formId,
                request,
                principal,
                ClientIpUtil.extractClientIp(httpRequest)
        ));
    }

    @PostMapping("/{formId}/decision")
    public ResponseEntity<ConsentFormDto> decideForm(
            @PathVariable Long formId,
            @Valid @RequestBody DirectorNoteRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(workflowService.acknowledgeFormAsDirector(
                formId,
                request,
                principal,
                ClientIpUtil.extractClientIp(httpRequest)
        ));
    }

    @PostMapping("/{formId}/close")
    public ResponseEntity<ConsentFormDto> closeForm(
            @PathVariable Long formId,
            @AuthenticationPrincipal CustomUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(workflowService.closeForm(
                formId,
                principal,
                ClientIpUtil.extractClientIp(httpRequest)
        ));
    }

    @GetMapping("/reports")
    public ResponseEntity<ReportsSummaryDto> getReportsSummary() {
        return ResponseEntity.ok(parentConsentService.getDirectorReportsSummary());
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<List<AuditLogDto>> getAuditLogs(
            @RequestParam(required = false) AuditActionType actionType
    ) {
        return ResponseEntity.ok(parentConsentService.getDirectorAuditLogs(actionType));
    }

    @GetMapping("/{formId}/pdf")
    public ResponseEntity<byte[]> downloadDirectorConsentPdf(
            @PathVariable Long formId,
            @RequestParam(required = false) Long studentId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        byte[] pdfBytes = consentPdfService.generateConsentSlipPdf(formId, studentId, principal);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(
                ContentDisposition.attachment().filename("ua-consent-form-" + formId + ".pdf").build()
        );
        return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
    }
}
