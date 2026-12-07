package edu.ua.parentconsent.service;

import edu.ua.parentconsent.dto.consent.ApprovalHistoryItemDto;
import edu.ua.parentconsent.dto.consent.AssignedStudentDto;
import edu.ua.parentconsent.dto.consent.ConsentFormDto;
import edu.ua.parentconsent.dto.consent.ConsentFormRequest;
import edu.ua.parentconsent.dto.consent.DirectorNoteRequest;
import edu.ua.parentconsent.dto.consent.PresidentDecisionRequest;
import edu.ua.parentconsent.dto.consent.SignatureSubmissionRequest;
import edu.ua.parentconsent.dto.consent.SignatureViewDto;
import edu.ua.parentconsent.entity.ConsentApproval;
import edu.ua.parentconsent.entity.ConsentForm;
import edu.ua.parentconsent.entity.ConsentFormStudent;
import edu.ua.parentconsent.entity.ElectronicSignature;
import edu.ua.parentconsent.entity.Faculty;
import edu.ua.parentconsent.entity.Section;
import edu.ua.parentconsent.entity.Student;
import edu.ua.parentconsent.entity.User;
import edu.ua.parentconsent.entity.enums.ApprovalAction;
import edu.ua.parentconsent.entity.enums.AuditActionType;
import edu.ua.parentconsent.entity.enums.ConsentFormStatus;
import edu.ua.parentconsent.entity.enums.SignerRole;
import edu.ua.parentconsent.entity.enums.UserRole;
import edu.ua.parentconsent.exception.ApiException;
import edu.ua.parentconsent.repository.ConsentApprovalRepository;
import edu.ua.parentconsent.repository.ConsentFormRepository;
import edu.ua.parentconsent.repository.ConsentFormStudentRepository;
import edu.ua.parentconsent.repository.ElectronicSignatureRepository;
import edu.ua.parentconsent.repository.FacultyRepository;
import edu.ua.parentconsent.repository.StudentRepository;
import edu.ua.parentconsent.repository.UserRepository;
import edu.ua.parentconsent.security.CustomUserPrincipal;
import edu.ua.parentconsent.util.AesGcmEncryptionUtil;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.Year;
import java.util.Base64;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Enforces the University of the Assumption consent form creation and
 * sequential approval workflow:
 * DRAFT -> PENDING_DIRECTOR -> (REJECTED | PENDING_PRESIDENT) -> (REJECTED | APPROVED_FOR_PARENTS).
 */
@Service
public class ConsentFormWorkflowService {

    private static final int MAX_SIGNATURE_BYTES = 512 * 1024;
    private static final Set<ConsentFormStatus> OFFICIAL_VISIBLE_STATUSES = EnumSet.of(
            ConsentFormStatus.PENDING_PRESIDENT,
            ConsentFormStatus.REJECTED,
            ConsentFormStatus.PENDING_DIRECTOR,
            ConsentFormStatus.APPROVED_FOR_PARENTS,
            ConsentFormStatus.CLOSED
    );

    private final ConsentFormRepository consentFormRepository;
    private final ConsentFormStudentRepository consentFormStudentRepository;
    private final ConsentApprovalRepository consentApprovalRepository;
    private final ElectronicSignatureRepository electronicSignatureRepository;
    private final FacultyRepository facultyRepository;
    private final StudentRepository studentRepository;
    private final UserRepository userRepository;
    private final AesGcmEncryptionUtil aesUtil;
    private final AuditLogService auditLogService;
    private final SecureRandom secureRandom = new SecureRandom();

    public ConsentFormWorkflowService(
            ConsentFormRepository consentFormRepository,
            ConsentFormStudentRepository consentFormStudentRepository,
            ConsentApprovalRepository consentApprovalRepository,
            ElectronicSignatureRepository electronicSignatureRepository,
            FacultyRepository facultyRepository,
            StudentRepository studentRepository,
            UserRepository userRepository,
            AesGcmEncryptionUtil aesUtil,
            AuditLogService auditLogService
    ) {
        this.consentFormRepository = consentFormRepository;
        this.consentFormStudentRepository = consentFormStudentRepository;
        this.consentApprovalRepository = consentApprovalRepository;
        this.electronicSignatureRepository = electronicSignatureRepository;
        this.facultyRepository = facultyRepository;
        this.studentRepository = studentRepository;
        this.userRepository = userRepository;
        this.aesUtil = aesUtil;
        this.auditLogService = auditLogService;
    }

    // ==================== FACULTY ACTIONS ====================

    @Transactional
    public ConsentFormDto createDraft(ConsentFormRequest request, CustomUserPrincipal principal, String ipAddress) {
        Faculty faculty = requireFacultyForPrincipal(principal);

        ConsentForm form = new ConsentForm(
                generateControlNumber(),
                faculty,
                request.adviserName().trim(),
                request.facultyInCharge().trim(),
                request.activityTitle().trim(),
                request.activityDescription().trim(),
                request.activityDate(),
                request.activityTime().trim(),
                request.attire().trim(),
                request.venue().trim(),
                request.departmentCollege().trim()
        );
        form.setStatus(ConsentFormStatus.DRAFT);
        form = consentFormRepository.save(form);

        replaceStudentAssignments(form, request.studentIds(), request.sectionIds());

        auditLogService.recordForUser(
                faculty.getUser(),
                AuditActionType.CONSENT_FORM_CREATED,
                "ConsentForm",
                form.getId(),
                "Created draft consent form " + form.getControlNumber(),
                ipAddress
        );

        return toDto(form);
    }

    @Transactional
    public ConsentFormDto updateForm(
            Long formId,
            ConsentFormRequest request,
            CustomUserPrincipal principal,
            String ipAddress
    ) {
        Faculty faculty = requireFacultyForPrincipal(principal);
        ConsentForm form = requireForm(formId);
        verifyFacultyOwnership(form, faculty);

        if (form.getStatus() != ConsentFormStatus.DRAFT && form.getStatus() != ConsentFormStatus.REJECTED) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Only DRAFT or REJECTED consent forms can be edited."
            );
        }

        form.setAdviserName(request.adviserName().trim());
        form.setFacultyInCharge(request.facultyInCharge().trim());
        form.setActivityTitle(request.activityTitle().trim());
        form.setActivityDescription(request.activityDescription().trim());
        form.setActivityDate(request.activityDate());
        form.setActivityTime(request.activityTime().trim());
        form.setAttire(request.attire().trim());
        form.setVenue(request.venue().trim());
        form.setDepartmentCollege(request.departmentCollege().trim());
        form = consentFormRepository.save(form);

        replaceStudentAssignments(form, request.studentIds(), request.sectionIds());

        auditLogService.recordForUser(
                faculty.getUser(),
                AuditActionType.CONSENT_FORM_UPDATED,
                "ConsentForm",
                form.getId(),
                "Updated consent form " + form.getControlNumber() + " (status: " + form.getStatus().name() + ")",
                ipAddress
        );

        return toDto(form);
    }

    @Transactional
    public ConsentFormDto submitForm(
            Long formId,
            SignatureSubmissionRequest request,
            CustomUserPrincipal principal,
            String ipAddress
    ) {
        Faculty faculty = requireFacultyForPrincipal(principal);
        ConsentForm form = requireForm(formId);
        verifyFacultyOwnership(form, faculty);

        if (form.getStatus() != ConsentFormStatus.DRAFT && form.getStatus() != ConsentFormStatus.REJECTED) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Only DRAFT or REJECTED consent forms can be submitted for SDO Director review."
            );
        }

        List<ConsentFormStudent> assigned = consentFormStudentRepository.findAllByConsentFormId(form.getId());
        if (assigned.isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Please assign at least one authorized student before submitting the consent form."
            );
        }

        ApprovalAction action = form.getStatus() == ConsentFormStatus.REJECTED
                ? ApprovalAction.RESUBMITTED
                : ApprovalAction.SUBMITTED;

        ElectronicSignature signature = saveSignature(
                faculty.getUser(),
                SignerRole.FACULTY,
                request.signatureDataUrl(),
                ipAddress
        );

        form.setStatus(ConsentFormStatus.PENDING_DIRECTOR);
        form.setSubmittedAt(Instant.now());
        form.setPresidentDecidedAt(null);
        form.setDirectorNotedAt(null);
        form = consentFormRepository.save(form);

        consentApprovalRepository.save(new ConsentApproval(
                form,
                faculty.getUser(),
                UserRole.FACULTY,
                action,
                null,
                signature
        ));

        auditLogService.recordForUser(
                faculty.getUser(),
                AuditActionType.CONSENT_FORM_SUBMITTED,
                "ConsentForm",
                form.getId(),
                action.name() + " consent form " + form.getControlNumber() + " to SDO Director",
                ipAddress
        );

        return toDto(form);
    }

    @Transactional(readOnly = true)
    public List<ConsentFormDto> getFacultyForms(CustomUserPrincipal principal, ConsentFormStatus status) {
        Faculty faculty = requireFacultyForPrincipal(principal);
        List<ConsentForm> forms = status == null
                ? consentFormRepository.findAllByCreatedByFacultyIdOrderByCreatedAtDesc(faculty.getId())
                : consentFormRepository.findAllByCreatedByFacultyIdAndStatusOrderByCreatedAtDesc(faculty.getId(), status);
        return forms.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public ConsentFormDto getFacultyFormById(Long formId, CustomUserPrincipal principal) {
        Faculty faculty = requireFacultyForPrincipal(principal);
        ConsentForm form = requireForm(formId);
        verifyFacultyOwnership(form, faculty);
        return toDto(form);
    }

    // ==================== UNIVERSITY PRESIDENT ACTIONS ====================

    @Transactional(readOnly = true)
    public List<ConsentFormDto> getPresidentForms(ConsentFormStatus status) {
        if (status == ConsentFormStatus.DRAFT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Draft forms have not been submitted for Presidential review.");
        }
        List<ConsentForm> forms = status == null
                ? consentFormRepository.findAllByStatusInOrderByCreatedAtDesc(OFFICIAL_VISIBLE_STATUSES)
                : consentFormRepository.findAllByStatusOrderByCreatedAtDesc(status);
        return forms.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public ConsentFormDto getPresidentFormById(Long formId) {
        ConsentForm form = requireForm(formId);
        if (form.getStatus() == ConsentFormStatus.DRAFT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Draft forms cannot be reviewed before Faculty submission.");
        }
        return toDto(form);
    }

    @Transactional
    public ConsentFormDto decideFormAsPresident(
            Long formId,
            PresidentDecisionRequest request,
            CustomUserPrincipal principal,
            String ipAddress
    ) {
        User presidentUser = requireActiveUser(principal, UserRole.PRESIDENT);
        ConsentForm form = requireForm(formId);

        if (form.getStatus() != ConsentFormStatus.PENDING_PRESIDENT) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Only forms with status PENDING_PRESIDENT can be approved or rejected by the University President."
            );
        }

        boolean approved = Boolean.TRUE.equals(request.approved());
        String trimmedComments = request.comments() != null ? request.comments().trim() : null;

        if (approved) {
            if (request.signatureDataUrl() == null || request.signatureDataUrl().isBlank()) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "University President electronic signature is required when approving a consent form."
                );
            }

            ElectronicSignature signature = saveSignature(
                    presidentUser,
                    SignerRole.PRESIDENT,
                    request.signerName(),
                    request.signatureDataUrl(),
                    ipAddress
            );

            form.setStatus(ConsentFormStatus.APPROVED_FOR_PARENTS);
            form.setPresidentDecidedAt(Instant.now());
            form = consentFormRepository.save(form);

            consentApprovalRepository.save(new ConsentApproval(
                    form,
                    presidentUser,
                    UserRole.PRESIDENT,
                    ApprovalAction.PRESIDENT_APPROVED,
                    trimmedComments,
                    signature
            ));

            auditLogService.recordForUser(
                    presidentUser,
                    AuditActionType.PRESIDENT_APPROVED,
                    "ConsentForm",
                    form.getId(),
                    "University President approved consent form " + form.getControlNumber(),
                    ipAddress
            );
        } else {
            if (trimmedComments == null || trimmedComments.isBlank()) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "Rejection comments are required when rejecting a consent form."
                );
            }

            form.setStatus(ConsentFormStatus.REJECTED);
            form.setPresidentDecidedAt(Instant.now());
            form = consentFormRepository.save(form);

            consentApprovalRepository.save(new ConsentApproval(
                    form,
                    presidentUser,
                    UserRole.PRESIDENT,
                    ApprovalAction.PRESIDENT_REJECTED,
                    trimmedComments,
                    null
            ));

            auditLogService.recordForUser(
                    presidentUser,
                    AuditActionType.PRESIDENT_REJECTED,
                    "ConsentForm",
                    form.getId(),
                    "University President rejected consent form " + form.getControlNumber(),
                    ipAddress
            );
        }

        return toDto(form);
    }

    // ==================== DIRECTOR (SDO) ACKNOWLEDGMENT ====================

    @Transactional(readOnly = true)
    public List<ConsentFormDto> getDirectorForms(ConsentFormStatus status) {
        if (status == ConsentFormStatus.DRAFT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Draft forms have not been submitted by Faculty yet.");
        }
        List<ConsentForm> forms = status == null
                ? consentFormRepository.findAllByStatusInOrderByCreatedAtDesc(OFFICIAL_VISIBLE_STATUSES)
                : consentFormRepository.findAllByStatusOrderByCreatedAtDesc(status);
        return forms.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public ConsentFormDto getDirectorFormById(Long formId) {
        ConsentForm form = requireForm(formId);
        if (form.getStatus() == ConsentFormStatus.DRAFT) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Draft forms cannot be viewed before submission.");
        }
        return toDto(form);
    }

    @Transactional
    public ConsentFormDto acknowledgeFormAsDirector(
            Long formId,
            DirectorNoteRequest request,
            CustomUserPrincipal principal,
            String ipAddress
    ) {
        User directorUser = requireActiveUser(principal, UserRole.DIRECTOR);
        ConsentForm form = requireForm(formId);

        if (form.getStatus() != ConsentFormStatus.PENDING_DIRECTOR) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Only forms with status PENDING_DIRECTOR can be acknowledged or rejected by the SDO Director."
            );
        }

        boolean approved = request.approved() == null || Boolean.TRUE.equals(request.approved());
        String trimmedComments = request.comments() != null ? request.comments().trim() : null;

        if (approved) {
            if (request.signatureDataUrl() == null || request.signatureDataUrl().isBlank()) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "SDO Director electronic signature is required when acknowledging a consent form."
                );
            }

            ElectronicSignature signature = saveSignature(
                    directorUser,
                    SignerRole.DIRECTOR,
                    request.signerName(),
                    request.signatureDataUrl(),
                    ipAddress
            );

            String noteComments = trimmedComments != null && !trimmedComments.isBlank()
                    ? trimmedComments
                    : "Noted by Student Discipline Office";

            form.setStatus(ConsentFormStatus.PENDING_PRESIDENT);
            form.setDirectorNotedAt(Instant.now());
            form = consentFormRepository.save(form);

            consentApprovalRepository.save(new ConsentApproval(
                    form,
                    directorUser,
                    UserRole.DIRECTOR,
                    ApprovalAction.DIRECTOR_NOTED,
                    noteComments,
                    signature
            ));

            auditLogService.recordForUser(
                    directorUser,
                    AuditActionType.DIRECTOR_NOTED,
                    "ConsentForm",
                    form.getId(),
                    "Director acknowledged (Noted by) consent form " + form.getControlNumber(),
                    ipAddress
            );
        } else {
            if (trimmedComments == null || trimmedComments.isBlank()) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "Rejection comments are required when rejecting a consent form."
                );
            }

            form.setStatus(ConsentFormStatus.REJECTED);
            form.setDirectorNotedAt(Instant.now());
            form = consentFormRepository.save(form);

            consentApprovalRepository.save(new ConsentApproval(
                    form,
                    directorUser,
                    UserRole.DIRECTOR,
                    ApprovalAction.DIRECTOR_REJECTED,
                    trimmedComments,
                    null
            ));

            auditLogService.recordForUser(
                    directorUser,
                    AuditActionType.DIRECTOR_REJECTED,
                    "ConsentForm",
                    form.getId(),
                    "Director rejected consent form " + form.getControlNumber(),
                    ipAddress
            );
        }

        return toDto(form);
    }

    @Transactional
    public ConsentFormDto closeForm(Long formId, CustomUserPrincipal principal, String ipAddress) {
        if (principal == null || (principal.getRole() != UserRole.FACULTY && principal.getRole() != UserRole.DIRECTOR)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only Faculty or the SDO Director can close a consent form.");
        }
        User actor = requireActiveUser(principal, principal.getRole());
        ConsentForm form = requireForm(formId);

        if (principal.getRole() == UserRole.FACULTY) {
            Faculty faculty = requireFacultyForPrincipal(principal);
            verifyFacultyOwnership(form, faculty);
        }

        if (form.getStatus() != ConsentFormStatus.APPROVED_FOR_PARENTS) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Only forms with status APPROVED_FOR_PARENTS can be closed."
            );
        }

        form.setStatus(ConsentFormStatus.CLOSED);
        form = consentFormRepository.save(form);

        auditLogService.recordForUser(
                actor,
                AuditActionType.CONSENT_FORM_UPDATED,
                "ConsentForm",
                form.getId(),
                "Closed consent form " + form.getControlNumber() + " (no further student/parent submissions allowed)",
                ipAddress
        );

        return toDto(form);
    }

    // ==================== STUDENT VISIBILITY ====================

    @Transactional(readOnly = true)
    public List<ConsentFormDto> getStudentApprovedForms(CustomUserPrincipal principal) {
        Student student = requireStudentForPrincipal(principal);
        List<ConsentFormStudent> assignments = consentFormStudentRepository
                .findAllByStudentIdAndConsentFormStatusOrderByAssignedAtDesc(
                        student.getId(),
                        ConsentFormStatus.APPROVED_FOR_PARENTS
                );
        return assignments.stream()
                .map(ConsentFormStudent::getConsentForm)
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public ConsentFormDto getStudentApprovedFormById(Long formId, CustomUserPrincipal principal) {
        Student student = requireStudentForPrincipal(principal);
        ConsentForm form = requireForm(formId);

        if (form.getStatus() != ConsentFormStatus.APPROVED_FOR_PARENTS) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "This consent form is not yet approved for student and parent access."
            );
        }

        boolean isAssigned = consentFormStudentRepository.existsByConsentFormIdAndStudentId(
                form.getId(),
                student.getId()
        );
        if (!isAssigned) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "You are not assigned to this consent form."
            );
        }

        return toDto(form);
    }

    // ==================== HELPERS ====================

    private Faculty requireFacultyForPrincipal(CustomUserPrincipal principal) {
        requireActiveUser(principal, UserRole.FACULTY);
        return facultyRepository.findByUserId(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Faculty profile not found for this account."));
    }

    private Student requireStudentForPrincipal(CustomUserPrincipal principal) {
        requireActiveUser(principal, UserRole.STUDENT);
        Student student = studentRepository.findByUserId(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "Student record not linked to this account."));
        if (!student.isAuthorizedRecord()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Student record is not authorized.");
        }
        return student;
    }

    private User requireActiveUser(CustomUserPrincipal principal, UserRole expectedRole) {
        if (principal == null || principal.getRole() != expectedRole) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You are not authorized to perform this action.");
        }
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User account not found."));
    }

    private ConsentForm requireForm(Long formId) {
        return consentFormRepository.findById(formId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Consent form not found."));
    }

    private void verifyFacultyOwnership(ConsentForm form, Faculty faculty) {
        if (!Objects.equals(form.getCreatedByFaculty().getId(), faculty.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only manage consent forms that you created.");
        }
    }

    private void replaceStudentAssignments(ConsentForm form, List<Long> studentIds, List<Long> sectionIds) {
        Map<Long, Student> resolvedStudents = new LinkedHashMap<>();

        if (sectionIds != null && !sectionIds.isEmpty()) {
            List<Student> sectionStudents = studentRepository
                    .findAllBySectionIdInAndAuthorizedRecordTrueOrderByLastNameAscFirstNameAsc(sectionIds);
            for (Student student : sectionStudents) {
                resolvedStudents.put(student.getId(), student);
            }
        }

        if (studentIds != null && !studentIds.isEmpty()) {
            List<Student> selectedStudents = studentRepository.findAllByIdInAndAuthorizedRecordTrue(studentIds);
            if (selectedStudents.size() != studentIds.stream().distinct().count()) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "One or more selected students do not match authorized university records."
                );
            }
            for (Student student : selectedStudents) {
                resolvedStudents.put(student.getId(), student);
            }
        }

        consentFormStudentRepository.deleteAllByConsentFormId(form.getId());
        consentFormStudentRepository.flush();

        for (Student student : resolvedStudents.values()) {
            consentFormStudentRepository.save(new ConsentFormStudent(form, student));
        }
    }

    private ElectronicSignature saveSignature(
            User signerUser,
            SignerRole signerRole,
            String signatureDataUrl,
            String ipAddress
    ) {
        return saveSignature(signerUser, signerRole, null, signatureDataUrl, ipAddress);
    }

    private ElectronicSignature saveSignature(
            User signerUser,
            SignerRole signerRole,
            String printedName,
            String signatureDataUrl,
            String ipAddress
    ) {
        String normalized = validateSignatureDataUrl(signatureDataUrl);
        String resolvedPrintedName = (printedName != null && !printedName.isBlank())
                ? printedName.trim()
                : signerUser.getFullName();
        ElectronicSignature signature = new ElectronicSignature(
                signerUser,
                signerRole,
                aesUtil.encrypt(resolvedPrintedName),
                aesUtil.encrypt(normalized),
                ipAddress
        );
        return electronicSignatureRepository.save(signature);
    }

    private String validateSignatureDataUrl(String signatureDataUrl) {
        if (signatureDataUrl == null || signatureDataUrl.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Electronic signature image is required.");
        }
        String trimmed = signatureDataUrl.trim();
        String base64Part;
        if (trimmed.startsWith("data:image/png;base64,")) {
            base64Part = trimmed.substring("data:image/png;base64,".length());
        } else if (trimmed.startsWith("data:image/jpeg;base64,")) {
            base64Part = trimmed.substring("data:image/jpeg;base64,".length());
        } else {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Electronic signature must be a valid PNG or JPEG image.");
        }

        try {
            byte[] decoded = Base64.getDecoder().decode(base64Part);
            if (decoded.length < 32) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Electronic signature cannot be empty.");
            }
            if (decoded.length > MAX_SIGNATURE_BYTES) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Electronic signature image exceeds the 512 KB size limit.");
            }
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Electronic signature data is malformed.");
        }

        return trimmed;
    }

    private String generateControlNumber() {
        String year = String.valueOf(Year.now().getValue());
        for (int attempt = 0; attempt < 5; attempt++) {
            int randomNum = 100000 + secureRandom.nextInt(900000);
            String candidate = "UA-PC-" + year + "-" + randomNum;
            if (consentFormRepository.findByControlNumber(candidate).isEmpty()) {
                return candidate;
            }
        }
        return "UA-PC-" + year + "-" + System.currentTimeMillis();
    }

    private ConsentFormDto toDto(ConsentForm form) {
        List<AssignedStudentDto> assignedStudents = consentFormStudentRepository
                .findAllByConsentFormId(form.getId())
                .stream()
                .map(cfs -> {
                    Student s = cfs.getStudent();
                    Section sec = s.getSection();
                    return new AssignedStudentDto(
                            s.getId(),
                            s.getStudentNumber(),
                            s.getFullName(),
                            s.getDepartmentCollege(),
                            sec.getId(),
                            sec.getYearLevel(),
                            sec.getSectionName()
                    );
                })
                .toList();

        List<ConsentApproval> approvals = consentApprovalRepository.findAllByConsentFormIdOrderByActedAtAsc(form.getId());
        List<ApprovalHistoryItemDto> historyItems = approvals.stream()
                .map(a -> new ApprovalHistoryItemDto(
                        a.getId(),
                        a.getActorUser().getFullName(),
                        a.getActorRole(),
                        a.getAction(),
                        a.getComments(),
                        a.getActedAt(),
                        a.getSignature() != null
                ))
                .toList();

        String latestRejectionComment = null;
        for (int i = approvals.size() - 1; i >= 0; i--) {
            ApprovalAction action = approvals.get(i).getAction();
            if (action == ApprovalAction.PRESIDENT_REJECTED || action == ApprovalAction.DIRECTOR_REJECTED) {
                latestRejectionComment = approvals.get(i).getComments();
                break;
            }
        }

        // Resolve signatures from the current submission cycle (starting at latest SUBMITTED/RESUBMITTED)
        int cycleStartIndex = -1;
        for (int i = approvals.size() - 1; i >= 0; i--) {
            ApprovalAction action = approvals.get(i).getAction();
            if (action == ApprovalAction.SUBMITTED || action == ApprovalAction.RESUBMITTED) {
                cycleStartIndex = i;
                break;
            }
        }

        SignatureViewDto facultySig = null;
        SignatureViewDto presidentSig = null;
        SignatureViewDto directorSig = null;

        if (cycleStartIndex >= 0) {
            for (int i = cycleStartIndex; i < approvals.size(); i++) {
                ConsentApproval entry = approvals.get(i);
                if (entry.getSignature() == null) {
                    continue;
                }
                if (entry.getAction() == ApprovalAction.SUBMITTED || entry.getAction() == ApprovalAction.RESUBMITTED) {
                    facultySig = toSignatureView(entry.getSignature());
                } else if (entry.getAction() == ApprovalAction.PRESIDENT_APPROVED) {
                    presidentSig = toSignatureView(entry.getSignature());
                } else if (entry.getAction() == ApprovalAction.DIRECTOR_NOTED) {
                    directorSig = toSignatureView(entry.getSignature());
                }
            }
        }

        return new ConsentFormDto(
                form.getId(),
                form.getControlNumber(),
                form.getStatus(),
                form.getAdviserName(),
                form.getFacultyInCharge(),
                form.getCreatedByFaculty().getUser().getFullName(),
                form.getActivityTitle(),
                form.getActivityDescription(),
                form.getActivityDate(),
                form.getActivityTime(),
                form.getAttire(),
                form.getVenue(),
                form.getDepartmentCollege(),
                form.getSubmittedAt(),
                form.getPresidentDecidedAt(),
                form.getDirectorNotedAt(),
                form.getCreatedAt(),
                form.getUpdatedAt(),
                latestRejectionComment,
                assignedStudents,
                historyItems,
                facultySig,
                presidentSig,
                directorSig
        );
    }

    private SignatureViewDto toSignatureView(ElectronicSignature sig) {
        return new SignatureViewDto(
                sig.getId(),
                sig.getSignerRole(),
                aesUtil.decrypt(sig.getSignerPrintedNameEncrypted()),
                aesUtil.decrypt(sig.getSignatureImageEncrypted()),
                sig.getSignedAt()
        );
    }
}
