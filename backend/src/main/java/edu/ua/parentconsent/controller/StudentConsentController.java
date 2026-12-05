package edu.ua.parentconsent.controller;

import edu.ua.parentconsent.dto.consent.ConsentFormDto;
import edu.ua.parentconsent.dto.consent.ParentConsentResponseDto;
import edu.ua.parentconsent.dto.consent.ParentConsentSubmitRequest;
import edu.ua.parentconsent.dto.consent.StudentConsentItemDto;
import edu.ua.parentconsent.dto.consent.StudentSignatureDto;
import edu.ua.parentconsent.dto.consent.StudentSignatureSubmitRequest;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Student-only endpoints returning consent forms assigned to the authenticated student
 * ONLY after both University President approval and Director acknowledgment are complete.
 */
@RestController
@RequestMapping("/api/student/consent-forms")
@PreAuthorize("hasRole('STUDENT')")
public class StudentConsentController {

    private final ConsentFormWorkflowService workflowService;
    private final ParentConsentService parentConsentService;
    private final ConsentPdfService consentPdfService;

    public StudentConsentController(
            ConsentFormWorkflowService workflowService,
            ParentConsentService parentConsentService,
            ConsentPdfService consentPdfService
    ) {
        this.workflowService = workflowService;
        this.parentConsentService = parentConsentService;
        this.consentPdfService = consentPdfService;
    }

    @GetMapping
    public ResponseEntity<List<ConsentFormDto>> listMyApprovedForms(
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return ResponseEntity.ok(workflowService.getStudentApprovedForms(principal));
    }

    @GetMapping("/{formId}")
    public ResponseEntity<ConsentFormDto> getMyApprovedForm(
            @PathVariable Long formId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return ResponseEntity.ok(workflowService.getStudentApprovedFormById(formId, principal));
    }

    @GetMapping("/items")
    public ResponseEntity<List<StudentConsentItemDto>> listMyConsentItems(
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        return ResponseEntity.ok(parentConsentService.getStudentConsentItems(principal));
    }

    @PostMapping("/{formId}/student-signature")
    public ResponseEntity<StudentSignatureDto> submitStudentSignature(
            @PathVariable Long formId,
            @Valid @RequestBody StudentSignatureSubmitRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        StudentSignatureDto saved = parentConsentService.submitStudentSignature(
                formId,
                request,
                principal,
                ClientIpUtil.extractClientIp(httpRequest)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PostMapping("/{formId}/parent-response")
    public ResponseEntity<ParentConsentResponseDto> submitParentResponse(
            @PathVariable Long formId,
            @Valid @RequestBody ParentConsentSubmitRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        ParentConsentResponseDto saved = parentConsentService.submitParentConsent(
                formId,
                request,
                principal,
                ClientIpUtil.extractClientIp(httpRequest)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping("/{formId}/pdf")
    public ResponseEntity<byte[]> downloadStudentConsentPdf(
            @PathVariable Long formId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        byte[] pdfBytes = consentPdfService.generateConsentSlipPdf(formId, null, principal);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(
                ContentDisposition.attachment().filename("ua-consent-form-" + formId + ".pdf").build()
        );
        return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
    }
}
