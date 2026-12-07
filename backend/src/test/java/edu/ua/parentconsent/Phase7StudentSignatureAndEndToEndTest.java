package edu.ua.parentconsent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.ua.parentconsent.entity.ElectronicSignature;
import edu.ua.parentconsent.entity.Faculty;
import edu.ua.parentconsent.entity.Section;
import edu.ua.parentconsent.entity.Student;
import edu.ua.parentconsent.entity.StudentConsentSignature;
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
import edu.ua.parentconsent.repository.StudentConsentSignatureRepository;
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
class Phase7StudentSignatureAndEndToEndTest {

    private static final String SAMPLE_SIGNATURE_DATA_URL =
            "data:image/png;base64," + Base64.getEncoder().encodeToString(
                    "UA-PHASE7-FIVE-SIGNATORY-PNG-BYTES-1234567890".getBytes(StandardCharsets.UTF_8)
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
    @Autowired private StudentConsentSignatureRepository studentConsentSignatureRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AuthRateLimitFilter authRateLimitFilter;

    @MockitoBean
    private JavaMailSender javaMailSender;

    private Student assignedStudent;
    private Student unassignedStudent;

    private String facultyToken;
    private String presidentToken;
    private String directorToken;
    private String assignedStudentToken;
    private String unassignedStudentToken;

    @BeforeEach
    void setUp() throws Exception {
        authRateLimitFilter.resetBuckets();

        parentConsentResponseRepository.deleteAll();
        studentConsentSignatureRepository.deleteAll();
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
        facultyRepository.save(new Faculty(facultyUser, "EMP-301", "CCS", "Faculty Adviser", directorUser));

        Section sectionA = sectionRepository.save(new Section("CCS", "BSIT", "4th Year", "IT-4A", "2026-2027"));
        Section sectionB = sectionRepository.save(new Section("CCS", "BSCS", "2nd Year", "CS-2A", "2026-2027"));

        User assignedUser = createActiveUser("Juan Dela Cruz", "juan@ua.edu.ph", "StudentPass123", UserRole.STUDENT);
        assignedStudent = new Student("2024-2001", "juan@ua.edu.ph", "Juan", null, "Dela Cruz", sectionA, "CCS");
        assignedStudent.setUser(assignedUser);
        assignedStudent = studentRepository.save(assignedStudent);

        User unassignedUser = createActiveUser("Ana Lopez", "ana@ua.edu.ph", "StudentPass123", UserRole.STUDENT);
        unassignedStudent = new Student("2024-2002", "ana@ua.edu.ph", "Ana", null, "Lopez", sectionB, "CCS");
        unassignedStudent.setUser(unassignedUser);
        unassignedStudent = studentRepository.save(unassignedStudent);

        facultyToken = login("faculty@ua.edu.ph", "FacultyPass123");
        presidentToken = login("president@ua.edu.ph", "PresidentPass123");
        directorToken = login("director@ua.edu.ph", "DirectorPass123");
        assignedStudentToken = login("juan@ua.edu.ph", "StudentPass123");
        unassignedStudentToken = login("ana@ua.edu.ph", "StudentPass123");
    }

    @Test
    void fullFiveSignatoryEndToEndWorkflowWithSecurityChecks() throws Exception {
        // 1. Faculty creates and submits -> PENDING_PRESIDENT
        MvcResult createResult = mockMvc.perform(post("/api/faculty/consent-forms")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.ofEntries(
                                Map.entry("adviserName", "Prof. Maria Santos"),
                                Map.entry("facultyInCharge", "Prof. Maria Santos"),
                                Map.entry("activityTitle", "UA Industry Immersion 2026"),
                                Map.entry("activityDescription", "Official senior IT industry visit."),
                                Map.entry("activityDate", "2026-12-28"),
                                Map.entry("activityTime", "7:30 AM - 5:00 PM"),
                                Map.entry("attire", "Official UA Uniform"),
                                Map.entry("venue", "Clark Freeport Zone"),
                                Map.entry("departmentCollege", "College of Computing Studies"),
                                Map.entry("studentIds", List.of(assignedStudent.getId())),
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

        // Student cannot sign before President & Director clearance (403 FORBIDDEN)
        mockMvc.perform(post("/api/student/consent-forms/" + formId + "/student-signature")
                        .header("Authorization", "Bearer " + assignedStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "acknowledgmentAccepted", true
                        ))))
                .andExpect(status().isForbidden());

        // 2. Director acknowledges -> PENDING_PRESIDENT
        mockMvc.perform(post("/api/director/consent-forms/" + formId + "/acknowledge")
                        .header("Authorization", "Bearer " + directorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "comments", "Noted by SDO"
                        ))))
                .andExpect(status().isOk());

        // 3. President approves -> APPROVED_FOR_PARENTS
        mockMvc.perform(post("/api/president/consent-forms/" + formId + "/decision")
                        .header("Authorization", "Bearer " + presidentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "approved", true,
                                "comments", "Approved",
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL
                        ))))
                .andExpect(status().isOk());

        // 4. Unassigned student and non-student roles cannot submit student signature (403 FORBIDDEN)
        mockMvc.perform(post("/api/student/consent-forms/" + formId + "/student-signature")
                        .header("Authorization", "Bearer " + unassignedStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "acknowledgmentAccepted", true
                        ))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/student/consent-forms/" + formId + "/student-signature")
                        .header("Authorization", "Bearer " + facultyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "acknowledgmentAccepted", true
                        ))))
                .andExpect(status().isForbidden());

        // Missing acknowledgment must fail (400 BAD_REQUEST)
        mockMvc.perform(post("/api/student/consent-forms/" + formId + "/student-signature")
                        .header("Authorization", "Bearer " + assignedStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "acknowledgmentAccepted", false
                        ))))
                .andExpect(status().isBadRequest());

        // Assigned student submits their electronic signature
        mockMvc.perform(post("/api/student/consent-forms/" + formId + "/student-signature")
                        .header("Authorization", "Bearer " + assignedStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "acknowledgmentAccepted", true
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.studentId").value(assignedStudent.getId()))
                .andExpect(jsonPath("$.studentName").value("Juan Dela Cruz"))
                .andExpect(jsonPath("$.acknowledgmentAccepted").value(true))
                .andExpect(jsonPath("$.signedAt").isNotEmpty());

        // Duplicate student signature must fail (409 CONFLICT)
        mockMvc.perform(post("/api/student/consent-forms/" + formId + "/student-signature")
                        .header("Authorization", "Bearer " + assignedStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "acknowledgmentAccepted", true
                        ))))
                .andExpect(status().isConflict());

        // Student signature must NOT replace Parent/Guardian response
        mockMvc.perform(get("/api/student/consent-forms/items")
                        .header("Authorization", "Bearer " + assignedStudentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].studentSignature.studentName").value("Juan Dela Cruz"))
                .andExpect(jsonPath("$[0].parentResponse").isEmpty());

        // Verify student signature is AES-256-GCM encrypted in DB
        List<StudentConsentSignature> storedStudentSigs = studentConsentSignatureRepository.findAll();
        assertThat(storedStudentSigs).hasSize(1);
        assertThat(storedStudentSigs.get(0).getStudentPrintedNameEncrypted()).doesNotContain("Juan Dela Cruz");
        ElectronicSignature storedSig = electronicSignatureRepository
                .findById(storedStudentSigs.get(0).getSignature().getId())
                .orElseThrow();
        assertThat(storedSig.getSignatureImageEncrypted()).doesNotContain("data:image/png;base64,");

        // 5. Parent/Guardian submits ALLOWED decision & signature
        mockMvc.perform(post("/api/student/consent-forms/" + formId + "/parent-response")
                        .header("Authorization", "Bearer " + assignedStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "ALLOWED",
                                "parentPrintedName", "Elena Dela Cruz",
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "attestationAccepted", true
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decision").value("ALLOWED"));

        // Faculty monitoring reflects both studentSigned=true and submitted=true
        mockMvc.perform(get("/api/faculty/consent-responses")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].responses[0].studentSigned").value(true))
                .andExpect(jsonPath("$[0].responses[0].submitted").value(true))
                .andExpect(jsonPath("$[0].responses[0].decision").value("ALLOWED"));

        // 6. Completed PDF generation with all 5 signatories
        MvcResult pdfResult = mockMvc.perform(get("/api/student/consent-forms/" + formId + "/pdf")
                        .header("Authorization", "Bearer " + assignedStudentToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        byte[] pdfBytes = pdfResult.getResponse().getContentAsByteArray();
        assertThat(pdfBytes.length).isGreaterThan(1000);
        assertThat(new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        // Verify AuditLog recorded STUDENT_SIGNATURE_SUBMITTED
        assertThat(auditLogRepository.findAll().stream().map(a -> a.getActionType()))
                .contains(AuditActionType.STUDENT_SIGNATURE_SUBMITTED, AuditActionType.PARENT_CONSENT_SUBMITTED);

        // 7. Faculty closes the form -> CLOSED (blocks any further student/parent submissions)
        mockMvc.perform(post("/api/faculty/consent-forms/" + formId + "/close")
                        .header("Authorization", "Bearer " + facultyToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        mockMvc.perform(post("/api/student/consent-forms/" + formId + "/parent-response")
                        .header("Authorization", "Bearer " + assignedStudentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "decision", "ALLOWED",
                                "parentPrintedName", "Late Parent",
                                "signatureDataUrl", SAMPLE_SIGNATURE_DATA_URL,
                                "attestationAccepted", true
                        ))))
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
}
