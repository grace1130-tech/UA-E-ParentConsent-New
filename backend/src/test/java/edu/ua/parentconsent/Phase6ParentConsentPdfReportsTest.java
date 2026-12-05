package edu.ua.parentconsent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.ua.parentconsent.entity.ElectronicSignature;
import edu.ua.parentconsent.entity.Faculty;
import edu.ua.parentconsent.entity.ParentConsentResponse;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.bootstrap.enabled=false",
        "app.security.auth-rate-limit-per-minute=100"
})
class Phase6ParentConsentPdfReportsTest {

    private static final String SAMPLE_SIGNATURE_DATA_URL =
            "data:image/png;base64," + Base64.getEncoder().encodeToString(
                    "UA-PHASE6-PARENT-SIGNATURE-PNG-BYTES-1234567890".getBytes(StandardCharsets.UTF_8)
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

    private Student studentOne;
    private Student studentTwo;
    private Student unassignedStudent;

    private String facultyToken;
    private String presidentToken;
    private String directorToken;
    private String studentOneToken;
    private String studentTwoToken;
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

        User facultyUser = createActiveUser("Prof. Maria Santos", "faculty@ua.edu.ph", "FacultyPass123", UserRole.FACULTY);
        facultyRepository.save(new Faculty(facultyUser, "EMP-201", "CCS", "Faculty Adviser", directorUser));

        Section sectionA = sectionRepository.save(new Section("CCS", "BSIT", "3rd Year", "IT-3A", "2026-2027"));
        Section sectionB = sectionRepository.save(new Section("CCS", "BSCS", "2nd Year", "CS-2B", "2026-2027"));

        User stuOneUser = createActiveUser("Juan Dela Cruz", "juan@ua.edu.ph", "StudentPass123", UserRole.STUDENT);
        studentOne = new Student("2024-1001", "juan@ua.edu.ph", "Juan", null, "Dela Cruz", sectionA, "CCS");
        studentOne.setUser(stuOneUser);
        studentOne = studentRepository.save(studentOne);

        User stuTwoUser = createActiveUser("Maria Clara", "maria@ua.edu.ph", "StudentPass123", UserRole.STUDENT);
        studentTwo = new Student("2024-1002", "maria@ua.edu.ph", "Maria", null, "Clara", sectionA, "CCS");
        studentTwo.setUser(stuTwoUser);
        studentTwo = studentRepository.save(studentTwo);

        User unauthUser = createActiveUser("Ana Lopez", "ana@ua.edu.ph", "StudentPass123", UserRole.STUDENT);
        unassignedStudent = new Student("2024-1003", "ana@ua.edu.ph", "Ana", null, "Lopez", sectionB, "CCS");
        unassignedStudent.setUser(unauthUser);
        unassignedStudent = studentRepository.save(unassignedStudent);

        facultyToken = login("faculty@ua.edu.ph", "FacultyPass123");
        presidentToken = login("president@ua.edu.ph", "PresidentPass123");
        directorToken = login("director@ua.edu.ph", "DirectorPass123");
        studentOneToken = login("juan@ua.edu.ph", "StudentPass123");
        studentTwoToken = login("maria@ua.edu.ph", "StudentPass123");
        unassignedStudentToken = login("ana@ua.edu.ph", "StudentPass123");
    }

    @Test
    void parentConsentSubmissionEncryptionDuplicatePreventionMonitoringPdfAndReports() throws Exception {
        // 1. Create and approve a form assigned to studentOne and studentTwo
        Long formId = createAndApproveForm(List.of(studentOne.getId(), studentTwo.getId()));

        // 2. StudentOne sees 1 pending item
        mockMvc.perform(get("/api/student/consent-forms/items")
                        .header("Authorization", "Bearer " + studentOneToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].form.id").value(formId))
                .andExpect(jsonPath("$[0].parentResponse").isEmpty());

        // 3. Unassigned student cannot submit parent response (403 FORBIDDEN)
        mockMvc.perform(post("/api/student/consent-forms/" + formId + "/parent-response")
                        .header("Authorization", "Bearer " + unassignedStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "ALLOWED",
                                "parentPrintedName", "Parent Unauthorized",
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "attestationAccepted", true
                        ))))
                .andExpect(status().isForbidden());

        // 4. Missing attestation must fail (400 BAD_REQUEST)
        mockMvc.perform(post("/api/student/consent-forms/" + formId + "/parent-response")
                        .header("Authorization", "Bearer " + studentOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "ALLOWED",
                                "parentPrintedName", "Elena Dela Cruz",
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "attestationAccepted", false
                        ))))
                .andExpect(status().isBadRequest());

        // 5. StudentOne submits Parent/Guardian ALLOWED response
        mockMvc.perform(post("/api/student/consent-forms/" + formId + "/parent-response")
                        .header("Authorization", "Bearer " + studentOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "ALLOWED",
                                "parentPrintedName", "Elena Dela Cruz",
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "attestationAccepted", true
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decision").value("ALLOWED"))
                .andExpect(jsonPath("$.parentPrintedName").value("Elena Dela Cruz"))
                .andExpect(jsonPath("$.attestationAccepted").value(true));

        // 6. Duplicate submission by StudentOne must be blocked (409 CONFLICT)
        mockMvc.perform(post("/api/student/consent-forms/" + formId + "/parent-response")
                        .header("Authorization", "Bearer " + studentOneToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "NOT_ALLOWED",
                                "parentPrintedName", "Elena Dela Cruz",
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "attestationAccepted", true
                        ))))
                .andExpect(status().isConflict());

        // 7. Verify parent name and signature are AES-256-GCM encrypted in DB (not plaintext)
        List<ParentConsentResponse> storedResponses = parentConsentResponseRepository.findAll();
        assertThat(storedResponses).hasSize(1);
        ParentConsentResponse stored = storedResponses.get(0);
        assertThat(stored.getParentPrintedNameEncrypted()).doesNotContain("Elena Dela Cruz");
        ElectronicSignature storedSig = electronicSignatureRepository.findById(stored.getSignature().getId()).orElseThrow();
        assertThat(storedSig.getSignatureImageEncrypted()).doesNotContain("data:image/png;base64,");

        // 8. StudentTwo submits NOT_ALLOWED
        mockMvc.perform(post("/api/student/consent-forms/" + formId + "/parent-response")
                        .header("Authorization", "Bearer " + studentTwoToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "NOT_ALLOWED",
                                "parentPrintedName", "Roberto Clara",
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "attestationAccepted", true
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decision").value("NOT_ALLOWED"));

        // 9. Faculty response monitoring reflects 2 assigned, 2 submitted, 1 allowed, 1 not allowed
        mockMvc.perform(get("/api/faculty/consent-responses")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].totalAssigned").value(2))
                .andExpect(jsonPath("$[0].submittedCount").value(2))
                .andExpect(jsonPath("$[0].pendingCount").value(0))
                .andExpect(jsonPath("$[0].allowedCount").value(1))
                .andExpect(jsonPath("$[0].notAllowedCount").value(1));

        // 10. Director reports summary & audit logs with filter
        mockMvc.perform(get("/api/director/consent-forms/reports")
                        .header("Authorization", "Bearer " + directorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approvedForParentsForms").value(1))
                .andExpect(jsonPath("$.totalAssignedSlips").value(2))
                .andExpect(jsonPath("$.submittedResponses").value(2))
                .andExpect(jsonPath("$.allowedCount").value(1))
                .andExpect(jsonPath("$.notAllowedCount").value(1))
                .andExpect(jsonPath("$.completionRatePercent").value(100.0));

        mockMvc.perform(get("/api/director/consent-forms/audit-logs")
                        .param("actionType", AuditActionType.PARENT_CONSENT_SUBMITTED.name())
                        .header("Authorization", "Bearer " + directorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // Non-director cannot access Director reports (403)
        mockMvc.perform(get("/api/director/consent-forms/reports")
                        .header("Authorization", "Bearer " + studentOneToken))
                .andExpect(status().isForbidden());

        // 11. PDF generation for Student, Faculty, and Director returns valid PDF bytes
        MvcResult studentPdf = mockMvc.perform(get("/api/student/consent-forms/" + formId + "/pdf")
                        .header("Authorization", "Bearer " + studentOneToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        assertThat(new String(studentPdf.getResponse().getContentAsByteArray(), 0, 5, StandardCharsets.US_ASCII))
                .isEqualTo("%PDF-");

        MvcResult facultyPdf = mockMvc.perform(get("/api/faculty/consent-forms/" + formId + "/pdf")
                        .param("studentId", String.valueOf(studentOne.getId()))
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        assertThat(new String(facultyPdf.getResponse().getContentAsByteArray(), 0, 5, StandardCharsets.US_ASCII))
                .isEqualTo("%PDF-");

        MvcResult directorPdf = mockMvc.perform(get("/api/director/consent-forms/" + formId + "/pdf")
                        .header("Authorization", "Bearer " + directorToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        assertThat(new String(directorPdf.getResponse().getContentAsByteArray(), 0, 5, StandardCharsets.US_ASCII))
                .isEqualTo("%PDF-");

        // Unassigned student cannot download PDF (403)
        mockMvc.perform(get("/api/student/consent-forms/" + formId + "/pdf")
                        .header("Authorization", "Bearer " + unassignedStudentToken))
                .andExpect(status().isForbidden());
    }

    private Long createAndApproveForm(List<Long> studentIds) throws Exception {
        MvcResult createResult = mockMvc.perform(post("/api/faculty/consent-forms")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("adviserName", "Prof. Maria Santos"),
                                Map.entry("facultyInCharge", "Prof. Maria Santos"),
                                Map.entry("activityTitle", "UA Leadership Camp 2026"),
                                Map.entry("activityDescription", "Overnight student leadership seminar."),
                                Map.entry("activityDate", "2026-12-22"),
                                Map.entry("activityTime", "8:00 AM - 5:00 PM"),
                                Map.entry("attire", "UA PE Uniform"),
                                Map.entry("venue", "UA Retreat House"),
                                Map.entry("departmentCollege", "College of Computing Studies"),
                                Map.entry("studentIds", studentIds),
                                Map.entry("sectionIds", List.of())
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        Long formId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/faculty/consent-forms/" + formId + "/submit")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/president/consent-forms/" + formId + "/decision")
                        .header("Authorization", "Bearer " + presidentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "approved", true,
                                "comments", "Approved",
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL
                        ))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/director/consent-forms/" + formId + "/acknowledge")
                        .header("Authorization", "Bearer " + directorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "comments", "Noted by SDO"
                        ))))
                .andExpect(status().isOk());

        return formId;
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
}
