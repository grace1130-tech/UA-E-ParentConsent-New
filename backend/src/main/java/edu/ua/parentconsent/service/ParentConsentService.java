package edu.ua.parentconsent.service;

import edu.ua.parentconsent.dto.consent.ConsentFormDto;
import edu.ua.parentconsent.dto.consent.FormResponseSummaryDto;
import edu.ua.parentconsent.dto.consent.ParentConsentResponseDto;
import edu.ua.parentconsent.dto.consent.ParentConsentSubmitRequest;
import edu.ua.parentconsent.dto.consent.StudentConsentItemDto;
import edu.ua.parentconsent.dto.consent.StudentResponseStatusDto;
import edu.ua.parentconsent.dto.consent.StudentSignatureDto;
import edu.ua.parentconsent.dto.consent.StudentSignatureSubmitRequest;
import edu.ua.parentconsent.dto.director.AuditLogDto;
import edu.ua.parentconsent.dto.director.ReportsSummaryDto;
import edu.ua.parentconsent.entity.AuditLog;
import edu.ua.parentconsent.entity.ConsentForm;
import edu.ua.parentconsent.entity.ConsentFormStudent;
import edu.ua.parentconsent.entity.ElectronicSignature;
import edu.ua.parentconsent.entity.Faculty;
import edu.ua.parentconsent.entity.ParentConsentResponse;
import edu.ua.parentconsent.entity.Section;
import edu.ua.parentconsent.entity.Student;
import edu.ua.parentconsent.entity.StudentConsentSignature;
import edu.ua.parentconsent.entity.enums.AuditActionType;
import edu.ua.parentconsent.entity.enums.ConsentFormStatus;
import edu.ua.parentconsent.entity.enums.ParentDecision;
import edu.ua.parentconsent.entity.enums.SignerRole;
import edu.ua.parentconsent.entity.enums.UserRole;
import edu.ua.parentconsent.exception.ApiException;
import edu.ua.parentconsent.repository.AuditLogRepository;
import edu.ua.parentconsent.repository.ConsentFormRepository;
import edu.ua.parentconsent.repository.ConsentFormStudentRepository;
import edu.ua.parentconsent.repository.ElectronicSignatureRepository;
import edu.ua.parentconsent.repository.FacultyRepository;
import edu.ua.parentconsent.repository.ParentConsentResponseRepository;
import edu.ua.parentconsent.repository.StudentConsentSignatureRepository;
import edu.ua.parentconsent.repository.StudentRepository;
import edu.ua.parentconsent.security.CustomUserPrincipal;
import edu.ua.parentconsent.util.AesGcmEncryptionUtil;
import edu.ua.parentconsent.util.SignatureValidationUtil;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Handles Phase 6 Parent/Guardian consent submission (via the student's device),
 * AES-256-GCM encryption of parent signatures, Faculty/Director response monitoring,
 * and institutional reports & audit logs.
 */
@Service
public class ParentConsentService {

    private static final Set<ConsentFormStatus> RELEASED_STATUSES = EnumSet.of(
            ConsentFormStatus.APPROVED_FOR_PARENTS,
            ConsentFormStatus.CLOSED
    );

    private final ConsentFormWorkflowService workflowService;
    private final ConsentFormRepository consentFormRepository;
    private final ConsentFormStudentRepository consentFormStudentRepository;
    private final ParentConsentResponseRepository parentConsentResponseRepository;
    private final StudentConsentSignatureRepository studentConsentSignatureRepository;
    private final ElectronicSignatureRepository electronicSignatureRepository;
    private final StudentRepository studentRepository;
    private final FacultyRepository facultyRepository;
    private final AuditLogRepository auditLogRepository;
    private final AesGcmEncryptionUtil aesUtil;
    private final AuditLogService auditLogService;

    public ParentConsentService(
            ConsentFormWorkflowService workflowService,
            ConsentFormRepository consentFormRepository,
            ConsentFormStudentRepository consentFormStudentRepository,
            ParentConsentResponseRepository parentConsentResponseRepository,
            StudentConsentSignatureRepository studentConsentSignatureRepository,
            ElectronicSignatureRepository electronicSignatureRepository,
            StudentRepository studentRepository,
            FacultyRepository facultyRepository,
            AuditLogRepository auditLogRepository,
            AesGcmEncryptionUtil aesUtil,
            AuditLogService auditLogService
    ) {
        this.workflowService = workflowService;
        this.consentFormRepository = consentFormRepository;
        this.consentFormStudentRepository = consentFormStudentRepository;
        this.parentConsentResponseRepository = parentConsentResponseRepository;
        this.studentConsentSignatureRepository = studentConsentSignatureRepository;
        this.electronicSignatureRepository = electronicSignatureRepository;
        this.studentRepository = studentRepository;
        this.facultyRepository = facultyRepository;
        this.auditLogRepository = auditLogRepository;
        this.aesUtil = aesUtil;
        this.auditLogService = auditLogService;
    }

    // ==================== STUDENT & PARENT/GUARDIAN SUBMISSION ====================

    @Transactional(readOnly = true)
    public List<StudentConsentItemDto> getStudentConsentItems(CustomUserPrincipal principal) {
        Student student = requireAuthorizedStudent(principal);
        List<ConsentFormDto> approvedForms = workflowService.getStudentApprovedForms(principal);
        List<StudentConsentItemDto> items = new ArrayList<>(approvedForms.size());

        for (ConsentFormDto formDto : approvedForms) {
            ConsentFormStudent assignment = consentFormStudentRepository
                    .findByConsentFormIdAndStudentId(formDto.id(), student.getId())
                    .orElse(null);
            StudentSignatureDto studentSignatureDto = assignment == null
                    ? null
                    : studentConsentSignatureRepository.findByConsentFormStudentId(assignment.getId())
                            .map(this::toStudentSignatureDto)
                            .orElse(null);
            ParentConsentResponseDto responseDto = assignment == null
                    ? null
                    : parentConsentResponseRepository.findByConsentFormStudentId(assignment.getId())
                            .map(this::toResponseDto)
                            .orElse(null);
            items.add(new StudentConsentItemDto(formDto, studentSignatureDto, responseDto));
        }
        return items;
    }

    @Transactional
    public StudentSignatureDto submitStudentSignature(
            Long formId,
            StudentSignatureSubmitRequest request,
            CustomUserPrincipal principal,
            String ipAddress
    ) {
        Student student = requireAuthorizedStudent(principal);
        ConsentForm form = consentFormRepository.findById(formId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Consent form not found."));

        if (form.getStatus() != ConsentFormStatus.APPROVED_FOR_PARENTS) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Student signature can only be submitted after University President approval and SDO Director acknowledgment."
            );
        }

        ConsentFormStudent assignment = consentFormStudentRepository
                .findByConsentFormIdAndStudentId(form.getId(), student.getId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        "You are not assigned to this consent form."
                ));

        if (studentConsentSignatureRepository.existsByConsentFormStudentId(assignment.getId())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "You have already submitted your student electronic signature for this consent form."
            );
        }

        if (!Boolean.TRUE.equals(request.acknowledgmentAccepted())) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Activity acknowledgment confirmation is required before submitting your signature."
            );
        }

        String normalizedSignature = SignatureValidationUtil.validateSignatureDataUrl(request.signatureDataUrl());
        String studentName = student.getFullName();

        ElectronicSignature signature = new ElectronicSignature(
                student.getUser(),
                SignerRole.STUDENT,
                aesUtil.encrypt(studentName),
                aesUtil.encrypt(normalizedSignature),
                ipAddress
        );
        signature = electronicSignatureRepository.save(signature);

        StudentConsentSignature studentSig = new StudentConsentSignature(
                assignment,
                student,
                aesUtil.encrypt(studentName),
                signature,
                true,
                Instant.now(),
                ipAddress
        );
        studentSig = studentConsentSignatureRepository.save(studentSig);

        auditLogService.recordForUser(
                student.getUser(),
                AuditActionType.STUDENT_SIGNATURE_SUBMITTED,
                "StudentConsentSignature",
                studentSig.getId(),
                "Student " + student.getStudentNumber() + " submitted electronic signature for form " + form.getControlNumber(),
                ipAddress
        );

        return toStudentSignatureDto(studentSig);
    }

    @Transactional
    public ParentConsentResponseDto submitParentConsent(
            Long formId,
            ParentConsentSubmitRequest request,
            CustomUserPrincipal principal,
            String ipAddress
    ) {
        Student student = requireAuthorizedStudent(principal);
        ConsentForm form = consentFormRepository.findById(formId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Consent form not found."));

        if (form.getStatus() != ConsentFormStatus.APPROVED_FOR_PARENTS) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Parent/guardian consent can only be submitted after University President approval and SDO Director acknowledgment."
            );
        }

        ConsentFormStudent assignment = consentFormStudentRepository
                .findByConsentFormIdAndStudentId(form.getId(), student.getId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        "You are not assigned to this consent form."
                ));

        if (parentConsentResponseRepository.existsByConsentFormStudentId(assignment.getId())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "A parent/guardian consent response has already been submitted for this consent form."
            );
        }

        if (!Boolean.TRUE.equals(request.attestationAccepted())) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Parent/guardian attestation confirmation is required before submitting."
            );
        }

        String normalizedSignature = SignatureValidationUtil.validateSignatureDataUrl(request.signatureDataUrl());
        String trimmedParentName = request.parentPrintedName().trim();

        ElectronicSignature signature = new ElectronicSignature(
                student.getUser(),
                SignerRole.PARENT,
                aesUtil.encrypt(trimmedParentName),
                aesUtil.encrypt(normalizedSignature),
                ipAddress
        );
        signature = electronicSignatureRepository.save(signature);

        ParentConsentResponse response = new ParentConsentResponse(
                assignment,
                request.decision(),
                aesUtil.encrypt(trimmedParentName),
                signature,
                true,
                Instant.now(),
                ipAddress
        );
        response = parentConsentResponseRepository.save(response);

        auditLogService.recordForUser(
                student.getUser(),
                AuditActionType.PARENT_CONSENT_SUBMITTED,
                "ParentConsentResponse",
                response.getId(),
                "Parent/guardian submitted " + request.decision().name()
                        + " for form " + form.getControlNumber()
                        + " (student " + student.getStudentNumber() + ")",
                ipAddress
        );

        return toResponseDto(response);
    }

    @Transactional(readOnly = true)
    public ParentConsentResponseDto getResponseForFormAndStudent(Long formId, Long studentId) {
        return consentFormStudentRepository.findByConsentFormIdAndStudentId(formId, studentId)
                .flatMap(cfs -> parentConsentResponseRepository.findByConsentFormStudentId(cfs.getId()))
                .map(this::toResponseDto)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public StudentSignatureDto getStudentSignatureForFormAndStudent(Long formId, Long studentId) {
        return consentFormStudentRepository.findByConsentFormIdAndStudentId(formId, studentId)
                .flatMap(cfs -> studentConsentSignatureRepository.findByConsentFormStudentId(cfs.getId()))
                .map(this::toStudentSignatureDto)
                .orElse(null);
    }

    // ==================== FACULTY RESPONSE MONITORING ====================

    @Transactional(readOnly = true)
    public List<FormResponseSummaryDto> getFacultyResponseSummaries(CustomUserPrincipal principal) {
        if (principal == null || principal.getRole() != UserRole.FACULTY) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Faculty access required.");
        }
        Faculty faculty = facultyRepository.findByUserId(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Faculty profile not found."));

        return consentFormRepository.findAllByCreatedByFacultyIdOrderByCreatedAtDesc(faculty.getId())
                .stream()
                .filter(form -> RELEASED_STATUSES.contains(form.getStatus()))
                .map(this::buildFormResponseSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public FormResponseSummaryDto getFacultyFormResponseSummary(Long formId, CustomUserPrincipal principal) {
        if (principal == null || principal.getRole() != UserRole.FACULTY) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Faculty access required.");
        }
        Faculty faculty = facultyRepository.findByUserId(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Faculty profile not found."));

        ConsentForm form = consentFormRepository.findById(formId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Consent form not found."));
        if (!Objects.equals(form.getCreatedByFaculty().getId(), faculty.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only monitor responses for consent forms you created.");
        }
        return buildFormResponseSummary(form);
    }

    // ==================== DIRECTOR REPORTS & AUDIT LOGS ====================

    @Transactional(readOnly = true)
    public ReportsSummaryDto getDirectorReportsSummary() {
        List<ConsentForm> allForms = consentFormRepository.findAllByOrderByCreatedAtDesc();
        List<FormResponseSummaryDto> summaries = allForms.stream()
                .filter(form -> RELEASED_STATUSES.contains(form.getStatus()))
                .map(this::buildFormResponseSummary)
                .toList();

        long totalAssigned = summaries.stream().mapToLong(FormResponseSummaryDto::totalAssigned).sum();
        long submitted = summaries.stream().mapToLong(FormResponseSummaryDto::submittedCount).sum();
        long pending = summaries.stream().mapToLong(FormResponseSummaryDto::pendingCount).sum();
        long allowed = summaries.stream().mapToLong(FormResponseSummaryDto::allowedCount).sum();
        long notAllowed = summaries.stream().mapToLong(FormResponseSummaryDto::notAllowedCount).sum();
        double completionRate = totalAssigned == 0
                ? 0.0
                : Math.round((submitted * 1000.0) / totalAssigned) / 10.0;

        return new ReportsSummaryDto(
                allForms.size(),
                summaries.size(),
                totalAssigned,
                submitted,
                pending,
                allowed,
                notAllowed,
                completionRate,
                summaries
        );
    }

    @Transactional(readOnly = true)
    public List<AuditLogDto> getDirectorAuditLogs(AuditActionType actionType) {
        List<AuditLog> logs = actionType == null
                ? auditLogRepository.findTop100ByOrderByCreatedAtDesc()
                : auditLogRepository.findAllByActionTypeOrderByCreatedAtDesc(actionType);

        return logs.stream()
                .map(log -> new AuditLogDto(
                        log.getId(),
                        log.getActorEmail(),
                        log.getActorRole(),
                        log.getActionType(),
                        log.getTargetEntity(),
                        log.getTargetId(),
                        log.getDetails(),
                        log.getIpAddress(),
                        log.getCreatedAt()
                ))
                .toList();
    }

    // ==================== HELPERS ====================

    private FormResponseSummaryDto buildFormResponseSummary(ConsentForm form) {
        List<ConsentFormStudent> assignments = consentFormStudentRepository.findAllByConsentFormId(form.getId());
        List<ParentConsentResponse> responses = parentConsentResponseRepository
                .findAllByConsentFormStudentConsentFormId(form.getId());
        List<StudentConsentSignature> studentSignatures = studentConsentSignatureRepository
                .findAllByConsentFormStudentConsentFormId(form.getId());

        Map<Long, ParentConsentResponse> responseByAssignmentId = new HashMap<>();
        for (ParentConsentResponse r : responses) {
            responseByAssignmentId.put(r.getConsentFormStudent().getId(), r);
        }
        Map<Long, StudentConsentSignature> studentSigByAssignmentId = new HashMap<>();
        for (StudentConsentSignature ss : studentSignatures) {
            studentSigByAssignmentId.put(ss.getConsentFormStudent().getId(), ss);
        }

        int allowedCount = 0;
        int notAllowedCount = 0;
        int submittedCount = 0;
        List<StudentResponseStatusDto> studentStatuses = new ArrayList<>(assignments.size());

        for (ConsentFormStudent cfs : assignments) {
            Student s = cfs.getStudent();
            Section sec = s.getSection();
            String sectionLabel = sec.getYearLevel() + " - " + sec.getSectionName();
            ParentConsentResponse pcr = responseByAssignmentId.get(cfs.getId());
            StudentConsentSignature scs = studentSigByAssignmentId.get(cfs.getId());
            boolean studentSigned = scs != null;
            Instant studentSignedAt = scs != null ? scs.getSignedAt() : null;

            if (pcr != null) {
                submittedCount++;
                if (pcr.getDecision() == ParentDecision.ALLOWED) {
                    allowedCount++;
                } else {
                    notAllowedCount++;
                }
                studentStatuses.add(new StudentResponseStatusDto(
                        s.getId(),
                        s.getStudentNumber(),
                        s.getFullName(),
                        sectionLabel,
                        s.getDepartmentCollege(),
                        studentSigned,
                        studentSignedAt,
                        true,
                        pcr.getDecision(),
                        aesUtil.decrypt(pcr.getParentPrintedNameEncrypted()),
                        pcr.getSubmittedAt()
                ));
            } else {
                studentStatuses.add(new StudentResponseStatusDto(
                        s.getId(),
                        s.getStudentNumber(),
                        s.getFullName(),
                        sectionLabel,
                        s.getDepartmentCollege(),
                        studentSigned,
                        studentSignedAt,
                        false,
                        null,
                        null,
                        null
                ));
            }
        }

        int totalAssigned = assignments.size();
        int pendingCount = totalAssigned - submittedCount;

        return new FormResponseSummaryDto(
                form.getId(),
                form.getControlNumber(),
                form.getActivityTitle(),
                form.getActivityDate(),
                form.getDepartmentCollege(),
                form.getStatus(),
                totalAssigned,
                submittedCount,
                pendingCount,
                allowedCount,
                notAllowedCount,
                studentStatuses
        );
    }

    private Student requireAuthorizedStudent(CustomUserPrincipal principal) {
        if (principal == null || principal.getRole() != UserRole.STUDENT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Student access required.");
        }
        Student student = studentRepository.findByUserId(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Student record not linked to this account."));
        if (!student.isAuthorizedRecord()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Student record is not authorized.");
        }
        return student;
    }

    private StudentSignatureDto toStudentSignatureDto(StudentConsentSignature studentSig) {
        ConsentFormStudent cfs = studentSig.getConsentFormStudent();
        ConsentForm form = cfs.getConsentForm();
        Student student = studentSig.getStudent();

        return new StudentSignatureDto(
                studentSig.getId(),
                form.getId(),
                form.getControlNumber(),
                student.getId(),
                student.getStudentNumber(),
                aesUtil.decrypt(studentSig.getStudentPrintedNameEncrypted()),
                aesUtil.decrypt(studentSig.getSignature().getSignatureImageEncrypted()),
                studentSig.isAcknowledgmentAccepted(),
                studentSig.getSignedAt()
        );
    }

    private ParentConsentResponseDto toResponseDto(ParentConsentResponse response) {
        ConsentFormStudent cfs = response.getConsentFormStudent();
        ConsentForm form = cfs.getConsentForm();
        Student student = cfs.getStudent();
        Section sec = student.getSection();

        return new ParentConsentResponseDto(
                response.getId(),
                form.getId(),
                form.getControlNumber(),
                form.getActivityTitle(),
                student.getId(),
                student.getStudentNumber(),
                student.getFullName(),
                sec.getYearLevel() + " - " + sec.getSectionName(),
                student.getDepartmentCollege(),
                response.getDecision(),
                aesUtil.decrypt(response.getParentPrintedNameEncrypted()),
                aesUtil.decrypt(response.getSignature().getSignatureImageEncrypted()),
                response.isAttestationAccepted(),
                response.getSubmittedAt()
        );
    }
}
