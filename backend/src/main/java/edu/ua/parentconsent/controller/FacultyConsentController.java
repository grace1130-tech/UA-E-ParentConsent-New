package edu.ua.parentconsent.controller;

import edu.ua.parentconsent.dto.consent.ConsentFormDto;
import edu.ua.parentconsent.dto.consent.ConsentFormRequest;
import edu.ua.parentconsent.dto.consent.FormResponseSummaryDto;
import edu.ua.parentconsent.dto.consent.SignatureSubmissionRequest;
import edu.ua.parentconsent.dto.director.SectionSummaryDto;
import edu.ua.parentconsent.dto.director.StudentRecordDto;
import edu.ua.parentconsent.entity.enums.ConsentFormStatus;
import edu.ua.parentconsent.security.CustomUserPrincipal;
import edu.ua.parentconsent.service.ConsentFormWorkflowService;
import edu.ua.parentconsent.service.ConsentPdfService;
import edu.ua.parentconsent.service.DirectorAccountService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Faculty-only endpoints for creating, editing, assigning students to,
 * signing, and submitting/resubmitting consent forms.
 */
@RestController
@RequestMapping("/api/faculty")
@PreAuthorize("hasRole('FACULTY')")
public class FacultyConsentController {

    private final ConsentFormWorkflowService workflowService;
    private final DirectorAccountService directorAccountService;
    private final ParentConsentService parentConsentService;
    private final ConsentPdfService consentPdfService;

    public FacultyConsentController(
            ConsentFormWorkflowService workflowService,
            DirectorAccountService directorAccountService,
            ParentConsentService parentConsentService,
            ConsentPdfService consentPdfService
    ) {
        this.workflowService = workflowService;
        this.directorAccountService = directorAccountService;
        this.parentConsentService = parentConsentService;
        this.consentPdfService = consentPdfService;
    }

    @GetMapping("/sections")
    public ResponseEntity<List<SectionSummaryDto>> listSections() {
        return ResponseEntity.ok(directorAccountService.listSections());
    }

    @GetMapping("/students")
    public ResponseEntity<List<StudentRecordDto>> listAuthorizedStudents() {
        return ResponseEntity.ok(directorAccountService.listStudentRecords());
    }

    @GetMapping("/consent-forms")
    public ResponseEntity<List<ConsentFormDto>> listMyForms(
            @AuthenticationPrincipal CustomUserPrincipal principal,
            @RequestParam(required = false) ConsentFormStatus status
    ) {
        return ResponseEntity.ok(workflowService.getFacultyForms(principal, status));
    }

    @GetMapping("/consent-forms/{formId}")
    public ResponseEntity<ConsentFormDto> getMyForm(
            @PathVariable Long formId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return ResponseEntity.ok(workflowService.getFacultyFormById(formId, principal));
    }

    @PostMapping("/consent-forms")
    public ResponseEntity<ConsentFormDto> createDraft(
            @Valid @RequestBody ConsentFormRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        ConsentFormDto created = workflowService.createDraft(
                request,
                principal,
                ClientIpUtil.extractClientIp(httpRequest)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/consent-forms/{formId}")
    public ResponseEntity<ConsentFormDto> updateForm(
            @PathVariable Long formId,
            @Valid @RequestBody ConsentFormRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(workflowService.updateForm(
                formId,
                request,
                principal,
                ClientIpUtil.extractClientIp(httpRequest)
        ));
    }

    @PostMapping("/consent-forms/{formId}/submit")
    public ResponseEntity<ConsentFormDto> submitForm(
            @PathVariable Long formId,
            @Valid @RequestBody SignatureSubmissionRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(workflowService.submitForm(
                formId,
                request,
                principal,
                ClientIpUtil.extractClientIp(httpRequest)
        ));
    }

    @PostMapping("/consent-forms/{formId}/close")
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

    @GetMapping("/consent-responses")
    public ResponseEntity<List<FormResponseSummaryDto>> listMyFormResponses(
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return ResponseEntity.ok(parentConsentService.getFacultyResponseSummaries(principal));
    }

    @GetMapping("/consent-forms/{formId}/responses")
    public ResponseEntity<FormResponseSummaryDto> getFormResponses(
            @PathVariable Long formId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return ResponseEntity.ok(parentConsentService.getFacultyFormResponseSummary(formId, principal));
    }

    @GetMapping("/consent-forms/{formId}/pdf")
    public ResponseEntity<byte[]> downloadFacultyConsentPdf(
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
