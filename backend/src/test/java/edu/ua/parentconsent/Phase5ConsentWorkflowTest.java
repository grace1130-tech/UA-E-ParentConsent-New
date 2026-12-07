package edu.ua.parentconsent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.ua.parentconsent.entity.ElectronicSignature;
import edu.ua.parentconsent.entity.Faculty;
import edu.ua.parentconsent.entity.Section;
import edu.ua.parentconsent.entity.Student;
import edu.ua.parentconsent.entity.User;
import edu.ua.parentconsent.entity.enums.AccountStatus;
import edu.ua.parentconsent.entity.enums.AuditActionType;
import edu.ua.parentconsent.entity.enums.UserRole;
import edu.ua.parentconsent.repository.AuditLogRepository;
import edu.ua.parentconsent.repository.ConsentApprovalRepository;
import edu.ua.parentconsent.repository.ConsentFormRepository;
import edu.ua.parentconsent.repository.ConsentFormStudentRepository;
import edu.ua.parentconsent.repository.ElectronicSignatureRepository;
import edu.ua.parentconsent.repository.EmailVerificationRepository;
import edu.ua.parentconsent.repository.FacultyRepository;
import edu.ua.parentconsent.repository.ParentConsentResponseRepository;
import edu.ua.parentconsent.repository.SectionRepository;
import edu.ua.parentconsent.repository.StudentRepository;
import edu.ua.parentconsent.repository.UserRepository;
import edu.ua.parentconsent.security.AuthRateLimitFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.bootstrap.enabled=false",
        "app.security.auth-rate-limit-per-minute=100"
})
class Phase5ConsentWorkflowTest {

    private static final String SAMPLE_SIGNATURE_DATA_URL =
            "data:image/png;base64," + Base64.getEncoder().encodeToString(
                    "UA-TEST-ELECTRONIC-SIGNATURE-PNG-BYTES-1234567890".getBytes(StandardCharsets.UTF_8)
            );

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private SectionRepository sectionRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private FacultyRepository facultyRepository;
    @Autowired private EmailVerificationRepository emailVerificationRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private ConsentFormRepository consentFormRepository;
    @Autowired private ConsentFormStudentRepository consentFormStudentRepository;
    @Autowired private ConsentApprovalRepository consentApprovalRepository;
    @Autowired private ElectronicSignatureRepository electronicSignatureRepository;
    @Autowired private ParentConsentResponseRepository parentConsentResponseRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AuthRateLimitFilter authRateLimitFilter;

    @MockitoBean
    private JavaMailSender javaMailSender;

    private Section sectionA;
    private Section sectionB;
    private Student assignedStudent;
    private Student unassignedStudent;
    private Student unauthorizedStudent;

    private String facultyToken;
    private String otherFacultyToken;
    private String presidentToken;
    private String directorToken;
    private String assignedStudentToken;
    private String unassignedStudentToken;

    @BeforeEach
    void setUp() throws Exception {
        authRateLimitFilter.resetBuckets();

        parentConsentResponseRepository.deleteAll();
        consentApprovalRepository.deleteAll();
        consentFormStudentRepository.deleteAll();
        consentFormRepository.deleteAll();
        electronicSignatureRepository.deleteAll();
        auditLogRepository.deleteAll();
        emailVerificationRepository.deleteAll();
        studentRepository.deleteAll();
        facultyRepository.deleteAll();
        sectionRepository.deleteAll();
        userRepository.deleteAll();

        User directorUser = createActiveUser("SDO Director", "director@ua.edu.ph", "DirectorPass123", UserRole.DIRECTOR);
        createActiveUser("University President", "president@ua.edu.ph", "PresidentPass123", UserRole.PRESIDENT);

        User facultyUser = createActiveUser("Prof. Maria Santos", "faculty1@ua.edu.ph", "FacultyPass123", UserRole.FACULTY);
        facultyRepository.save(new Faculty(facultyUser, "EMP-101", "CCS", "Faculty Adviser", directorUser));

        User otherFacultyUser = createActiveUser("Prof. Jose Reyes", "faculty2@ua.edu.ph", "FacultyPass123", UserRole.FACULTY);
        facultyRepository.save(new Faculty(otherFacultyUser, "EMP-102", "CBA", "Faculty Adviser", directorUser));

        sectionA = sectionRepository.save(new Section("CCS", "BSIT", "3rd Year", "IT-3A", "2026-2027"));
        sectionB = sectionRepository.save(new Section("CCS", "BSCS", "2nd Year", "CS-2B", "2026-2027"));

        User assignedStudentUser = createActiveUser("Juan Dela Cruz", "juan@ua.edu.ph", "StudentPass123", UserRole.STUDENT);
        assignedStudent = new Student("2024-0001", "juan@ua.edu.ph", "Juan", null, "Dela Cruz", sectionA, "CCS");
        assignedStudent.setUser(assignedStudentUser);
        assignedStudent = studentRepository.save(assignedStudent);

        User unassignedStudentUser = createActiveUser("Ana Lopez", "ana@ua.edu.ph", "StudentPass123", UserRole.STUDENT);
        unassignedStudent = new Student("2024-0002", "ana@ua.edu.ph", "Ana", null, "Lopez", sectionB, "CCS");
        unassignedStudent.setUser(unassignedStudentUser);
        unassignedStudent = studentRepository.save(unassignedStudent);

        unauthorizedStudent = new Student("2024-0999", "unauth@ua.edu.ph", "Unauth", null, "Student", sectionA, "CCS");
        unauthorizedStudent.setAuthorizedRecord(false);
        unauthorizedStudent = studentRepository.save(unauthorizedStudent);

        facultyToken = login("faculty1@ua.edu.ph", "FacultyPass123");
        otherFacultyToken = login("faculty2@ua.edu.ph", "FacultyPass123");
        presidentToken = login("president@ua.edu.ph", "PresidentPass123");
        directorToken = login("director@ua.edu.ph", "DirectorPass123");
        assignedStudentToken = login("juan@ua.edu.ph", "StudentPass123");
        unassignedStudentToken = login("ana@ua.edu.ph", "StudentPass123");
    }

    @Test
    void completeApprovalWorkflowAndStudentVisibilityRestrictions() throws Exception {
        // 1. Faculty creates a DRAFT form assigned to Section A (contains assignedStudent)
        MvcResult createResult = mockMvc.perform(post("/api/faculty/consent-forms")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildFormPayload(
                                "CCS Tech Summit 2026",
                                List.of(),
                                List.of(sectionA.getId())
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.assignedStudents.length()").value(1))
                .andExpect(jsonPath("$.assignedStudents[0].studentNumber").value("2024-0001"))
                .andReturn();

        Long formId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // President, Director, and Student cannot view a DRAFT form
        mockMvc.perform(get("/api/president/consent-forms/" + formId)
                        .header("Authorization", "Bearer " + presidentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/director/consent-forms/" + formId)
                        .header("Authorization", "Bearer " + directorToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/student/consent-forms")
                        .header("Authorization", "Bearer " + assignedStudentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/student/consent-forms/" + formId)
                        .header("Authorization", "Bearer " + assignedStudentToken))
                .andExpect(status().isForbidden());

        // 2. Faculty signs & submits -> PENDING_DIRECTOR
        mockMvc.perform(post("/api/faculty/consent-forms/" + formId + "/submit")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_DIRECTOR"))
                .andExpect(jsonPath("$.facultySignature.signerPrintedName").value("Prof. Maria Santos"));

        // Student still cannot see PENDING_DIRECTOR form
        mockMvc.perform(get("/api/student/consent-forms")
                        .header("Authorization", "Bearer " + assignedStudentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // 3. Director provides "Noted by" acknowledgment -> PENDING_PRESIDENT
        mockMvc.perform(post("/api/director/consent-forms/" + formId + "/acknowledge")
                        .header("Authorization", "Bearer " + directorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "approved", true,
                                "signerName", "Dr. Elena Reyes (SDO Director)",
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "comments", "Noted by Student Discipline Office"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_PRESIDENT"))
                .andExpect(jsonPath("$.directorNotedAt").isNotEmpty())
                .andExpect(jsonPath("$.directorSignature.signerPrintedName").value("Dr. Elena Reyes (SDO Director)"));

        // Duplicate Director acknowledgment must be blocked (409 CONFLICT)
        mockMvc.perform(post("/api/director/consent-forms/" + formId + "/acknowledge")
                        .header("Authorization", "Bearer " + directorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "approved", true,
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL
                        ))))
                .andExpect(status().isConflict());

        // Student STILL cannot see PENDING_PRESIDENT form before University President final approval
        mockMvc.perform(get("/api/student/consent-forms")
                        .header("Authorization", "Bearer " + assignedStudentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/student/consent-forms/" + formId)
                        .header("Authorization", "Bearer " + assignedStudentToken))
                .andExpect(status().isForbidden());

        // 4. President approves with signature as final -> APPROVED_FOR_PARENTS
        mockMvc.perform(post("/api/president/consent-forms/" + formId + "/decision")
                        .header("Authorization", "Bearer " + presidentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "approved", true,
                                "signerName", "Fr. Juan Dela Cruz, O.P.",
                                "comments", "Approved for educational trip.",
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED_FOR_PARENTS"))
                .andExpect(jsonPath("$.presidentSignature.signerPrintedName").value("Fr. Juan Dela Cruz, O.P."));

        // Duplicate President approval must be blocked (409 CONFLICT)
        mockMvc.perform(post("/api/president/consent-forms/" + formId + "/decision")
                        .header("Authorization", "Bearer " + presidentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "approved", true,
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL
                        ))))
                .andExpect(status().isConflict());

        // 5. Assigned student CAN now see the form, while unassigned student CANNOT
        mockMvc.perform(get("/api/student/consent-forms")
                        .header("Authorization", "Bearer " + assignedStudentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(formId))
                .andExpect(jsonPath("$[0].facultySignature").isNotEmpty())
                .andExpect(jsonPath("$[0].presidentSignature").isNotEmpty())
                .andExpect(jsonPath("$[0].directorSignature").isNotEmpty());

        mockMvc.perform(get("/api/student/consent-forms")
                        .header("Authorization", "Bearer " + unassignedStudentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/student/consent-forms/" + formId)
                        .header("Authorization", "Bearer " + unassignedStudentToken))
                .andExpect(status().isForbidden());

        // 6. Verify electronic signatures are encrypted in DB & audit logs were recorded
        List<ElectronicSignature> signatures = electronicSignatureRepository.findAll();
        assertThat(signatures).hasSize(3);
        for (ElectronicSignature sig : signatures) {
            assertThat(sig.getSignatureImageEncrypted()).doesNotContain("data:image/png;base64,");
        }

        List<AuditActionType> auditTypes = auditLogRepository.findAll().stream()
                .map(a -> a.getActionType())
                .toList();
        assertThat(auditTypes).contains(
                AuditActionType.CONSENT_FORM_CREATED,
                AuditActionType.CONSENT_FORM_SUBMITTED,
                AuditActionType.PRESIDENT_APPROVED,
                AuditActionType.DIRECTOR_NOTED
        );
    }

    @Test
    void rejectionRevisionAndResubmissionWorkflow() throws Exception {
        // Create & submit form
        MvcResult createResult = mockMvc.perform(post("/api/faculty/consent-forms")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildFormPayload(
                                "Initial Field Trip",
                                List.of(assignedStudent.getId()),
                                List.of()
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long formId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/faculty/consent-forms/" + formId + "/submit")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL
                        ))))
                .andExpect(status().isOk());

        // Director rejecting without comments must fail (400 BAD_REQUEST)
        mockMvc.perform(post("/api/director/consent-forms/" + formId + "/decision")
                        .header("Authorization", "Bearer " + directorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "approved", false,
                                "comments", "   "
                        ))))
                .andExpect(status().isBadRequest());

        // Director rejects with required comments -> REJECTED
        mockMvc.perform(post("/api/director/consent-forms/" + formId + "/decision")
                        .header("Authorization", "Bearer " + directorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "approved", false,
                                "comments", "Please specify emergency contact and exact departure time."
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.latestRejectionComment")
                        .value("Please specify emergency contact and exact departure time."));

        // President cannot decide a REJECTED form
        mockMvc.perform(post("/api/president/consent-forms/" + formId + "/decision")
                        .header("Authorization", "Bearer " + presidentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "approved", true,
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL
                        ))))
                .andExpect(status().isConflict());

        // Faculty revises and resubmits
        mockMvc.perform(put("/api/faculty/consent-forms/" + formId)
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildFormPayload(
                                "Revised Field Trip (With Emergency Protocol)",
                                List.of(assignedStudent.getId()),
                                List.of()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activityTitle").value("Revised Field Trip (With Emergency Protocol)"));

        mockMvc.perform(post("/api/faculty/consent-forms/" + formId + "/submit")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_DIRECTOR"))
                .andExpect(jsonPath("$.approvalHistory.length()").value(3))
                .andExpect(jsonPath("$.approvalHistory[2].action").value("RESUBMITTED"));
    }

    @Test
    void unauthorizedAccessAndValidationGuards() throws Exception {
        // Creating a form with unauthorized student record must fail
        mockMvc.perform(post("/api/faculty/consent-forms")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildFormPayload(
                                "Unauthorized Student Test",
                                List.of(unauthorizedStudent.getId()),
                                List.of()
                        ))))
                .andExpect(status().isBadRequest());

        // Create draft with 0 students -> submitting must fail (400 BAD_REQUEST)
        MvcResult emptyDraftResult = mockMvc.perform(post("/api/faculty/consent-forms")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildFormPayload(
                                "Empty Student Draft",
                                List.of(),
                                List.of()
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long formId = objectMapper.readTree(emptyDraftResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/faculty/consent-forms/" + formId + "/submit")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL
                        ))))
                .andExpect(status().isBadRequest());

        // Another faculty member cannot edit or submit this form
        mockMvc.perform(put("/api/faculty/consent-forms/" + formId)
                        .header("Authorization", "Bearer " + otherFacultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildFormPayload(
                                "Hijacked Form",
                                List.of(assignedStudent.getId()),
                                List.of()
                        ))))
                .andExpect(status().isForbidden());

        // Non-President roles cannot access President endpoints
        mockMvc.perform(get("/api/president/consent-forms")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/president/consent-forms")
                        .header("Authorization", "Bearer " + directorToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/president/consent-forms")
                        .header("Authorization", "Bearer " + assignedStudentToken))
                .andExpect(status().isForbidden());

        // Non-Director roles cannot access Director endpoints
        mockMvc.perform(get("/api/director/consent-forms")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/director/consent-forms")
                        .header("Authorization", "Bearer " + presidentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/director/consent-forms")
                        .header("Authorization", "Bearer " + assignedStudentToken))
                .andExpect(status().isForbidden());
    }

    private User createActiveUser(String fullName, String email, String rawPassword, UserRole role) {
        User user = new User(fullName, email, passwordEncoder.encode(rawPassword), role);
        user.setEmailVerified(true);
        user.setAccountStatus(AccountStatus.ACTIVE);
        return userRepository.save(user);
    }

    private String login(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.get("accessToken").asText();
    }

    private Map<String, Object> buildFormPayload(String title, List<Long> studentIds, List<Long> sectionIds) {
        return Map.ofEntries(
                Map.entry("adviserName", "Prof. Maria Santos"),
                Map.entry("facultyInCharge", "Prof. Maria Santos"),
                Map.entry("activityTitle", title),
                Map.entry("activityDescription", "Official academic activity for UA students."),
                Map.entry("activityDate", "2026-12-20"),
                Map.entry("activityTime", "8:00 AM - 4:00 PM"),
                Map.entry("attire", "Official UA Uniform"),
                Map.entry("venue", "UA Auditorium"),
                Map.entry("departmentCollege", "College of Computing Studies"),
                Map.entry("studentIds", studentIds),
                Map.entry("sectionIds", sectionIds)
        );
    }
}
