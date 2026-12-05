package edu.ua.parentconsent.controller;

import edu.ua.parentconsent.dto.consent.ConsentFormDto;
import edu.ua.parentconsent.dto.consent.PresidentDecisionRequest;
import edu.ua.parentconsent.entity.enums.ConsentFormStatus;
import edu.ua.parentconsent.security.CustomUserPrincipal;
import edu.ua.parentconsent.service.ConsentFormWorkflowService;
import edu.ua.parentconsent.util.ClientIpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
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
 * University President endpoints for reviewing, approving (with electronic signature),
 * and rejecting (with comments) submitted consent forms.
 */
@RestController
@RequestMapping("/api/president/consent-forms")
@PreAuthorize("hasRole('PRESIDENT')")
public class PresidentConsentController {

    private final ConsentFormWorkflowService workflowService;

    public PresidentConsentController(ConsentFormWorkflowService workflowService) {
        this.workflowService = workflowService;
    }

    @GetMapping
    public ResponseEntity<List<ConsentFormDto>> listForms(
            @RequestParam(required = false) ConsentFormStatus status
    ) {
        return ResponseEntity.ok(workflowService.getPresidentForms(status));
    }

    @GetMapping("/{formId}")
    public ResponseEntity<ConsentFormDto> getForm(@PathVariable Long formId) {
        return ResponseEntity.ok(workflowService.getPresidentFormById(formId));
    }

    @PostMapping("/{formId}/decision")
    public ResponseEntity<ConsentFormDto> decideForm(
            @PathVariable Long formId,
            @Valid @RequestBody PresidentDecisionRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(workflowService.decideFormAsPresident(
                formId,
                request,
                principal,
                ClientIpUtil.extractClientIp(httpRequest)
        ));
    }
}
