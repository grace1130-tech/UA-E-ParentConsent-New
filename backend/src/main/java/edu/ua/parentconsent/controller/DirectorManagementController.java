package edu.ua.parentconsent.controller;

import edu.ua.parentconsent.dto.auth.MessageResponse;
import edu.ua.parentconsent.dto.auth.UserSummaryDto;
import edu.ua.parentconsent.dto.director.CreateFacultyRequest;
import edu.ua.parentconsent.dto.director.CreateSectionRequest;
import edu.ua.parentconsent.dto.director.CreateStudentRecordRequest;
import edu.ua.parentconsent.dto.director.FacultySummaryDto;
import edu.ua.parentconsent.dto.director.SectionSummaryDto;
import edu.ua.parentconsent.dto.director.StudentRecordDto;
import edu.ua.parentconsent.dto.director.UpdateAccountStatusRequest;
import edu.ua.parentconsent.security.CustomUserPrincipal;
import edu.ua.parentconsent.service.DirectorAccountService;
import edu.ua.parentconsent.util.ClientIpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Director-only endpoints for creating Faculty accounts and managing
 * academic sections and authorized student records.
 */
@RestController
@RequestMapping("/api/director")
@PreAuthorize("hasRole('DIRECTOR')")
public class DirectorManagementController {

    private final DirectorAccountService directorAccountService;

    public DirectorManagementController(DirectorAccountService directorAccountService) {
        this.directorAccountService = directorAccountService;
    }

    @PostMapping("/faculty")
    public ResponseEntity<FacultySummaryDto> createFaculty(
            @Valid @RequestBody CreateFacultyRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal,
            HttpServletRequest httpRequest
    ) {
        FacultySummaryDto created = directorAccountService.createFacultyAccount(
                request,
                principal,
                ClientIpUtil.extractClientIp(httpRequest)
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/faculty")
    public ResponseEntity<List<FacultySummaryDto>> listFaculty() {
        return ResponseEntity.ok(directorAccountService.listFaculty());
    }

    @PostMapping("/sections")
    public ResponseEntity<SectionSummaryDto> createSection(@Valid @RequestBody CreateSectionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(directorAccountService.createSection(request));
    }

    @GetMapping("/sections")
    public ResponseEntity<List<SectionSummaryDto>> listSections() {
        return ResponseEntity.ok(directorAccountService.listSections());
    }

    @PostMapping("/students")
    public ResponseEntity<StudentRecordDto> createStudentRecord(@Valid @RequestBody CreateStudentRecordRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(directorAccountService.createStudentRecord(request));
    }

    @GetMapping("/students")
    public ResponseEntity<List<StudentRecordDto>> listStudentRecords() {
        return ResponseEntity.ok(directorAccountService.listStudentRecords());
    }

    @PatchMapping("/accounts/{userId}/status")
    public ResponseEntity<UserSummaryDto> updateAccountStatus(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateAccountStatusRequest request
    ) {
        return ResponseEntity.ok(directorAccountService.updateManagedAccountStatus(userId, request));
    }

    @PostMapping("/faculty/{userId}/resend-otp")
    public ResponseEntity<MessageResponse> resendFacultyOtp(
            @PathVariable Long userId,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(directorAccountService.resendFacultyVerificationOtp(
                userId,
                ClientIpUtil.extractClientIp(httpRequest)
        ));
    }
}
