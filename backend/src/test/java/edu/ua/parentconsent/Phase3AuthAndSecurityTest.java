package edu.ua.parentconsent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.ua.parentconsent.entity.EmailVerification;
import edu.ua.parentconsent.entity.Section;
import edu.ua.parentconsent.entity.Student;
import edu.ua.parentconsent.entity.User;
import edu.ua.parentconsent.entity.enums.AccountStatus;
import edu.ua.parentconsent.entity.enums.AuditActionType;
import edu.ua.parentconsent.entity.enums.UserRole;
import edu.ua.parentconsent.entity.enums.VerificationPurpose;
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
import edu.ua.parentconsent.util.OtpHashUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.bootstrap.enabled=true",
        "app.bootstrap.director-name=SDO Director",
        "app.bootstrap.director-email=director@ua.edu.ph",
        "app.bootstrap.director-password=DirectorPass123",
        "app.bootstrap.president-name=University President",
        "app.bootstrap.president-email=president@ua.edu.ph",
        "app.bootstrap.president-password=PresidentPass123",
        "app.security.auth-rate-limit-per-minute=10"
})
class Phase3AuthAndSecurityTest {

    private static final Pattern OTP_PATTERN = Pattern.compile("Verification Code: (\\d{6})");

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
    @Autowired private OtpHashUtil otpHashUtil;
    @Autowired private AuthRateLimitFilter authRateLimitFilter;

    @MockitoBean
    private JavaMailSender javaMailSender;

    private Section defaultSection;

    @BeforeEach
    void setUp() {
        authRateLimitFilter.resetBuckets();
        reset(javaMailSender);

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

        User director = new User("SDO Director", "director@ua.edu.ph", passwordEncoder.encode("DirectorPass123"), UserRole.DIRECTOR);
        director.setEmailVerified(true);
        director.setAccountStatus(AccountStatus.ACTIVE);
        userRepository.save(director);

        User president = new User("University President", "president@ua.edu.ph", passwordEncoder.encode("PresidentPass123"), UserRole.PRESIDENT);
        president.setEmailVerified(true);
        president.setAccountStatus(AccountStatus.ACTIVE);
        userRepository.save(president);

        defaultSection = sectionRepository.save(new Section("CCS", "BSIT", "3rd Year", "IT-3A", "2026-2027"));
    }

    @Test
    void studentRegistrationOtpVerificationLoginAndRoleIsolationFlow() throws Exception {
        studentRepository.save(new Student(
                "2024-0101",
                "juan.delacruz@ua.edu.ph",
                "Juan",
                null,
                "Dela Cruz",
                defaultSection,
                "CCS"
        ));

        // 1. Register authorized student
        mockMvc.perform(post("/api/auth/register/student")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "studentNumber", "2024-0101",
                                "email", "juan.delacruz@ua.edu.ph",
                                "fullName", "Juan Dela Cruz",
                                "password", "StudentPass123"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").exists());

        String otpCode = extractLastSentOtp();

        // Stored OTP must be hashed, not plain text
        EmailVerification storedOtp = emailVerificationRepository
                .findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc("juan.delacruz@ua.edu.ph", VerificationPurpose.REGISTRATION)
                .orElseThrow();
        assertThat(storedOtp.getOtpHash()).isNotEqualTo(otpCode);

        // 2. Unverified login must be rejected
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "juan.delacruz@ua.edu.ph",
                                "password", "StudentPass123"
                        ))))
                .andExpect(status().isForbidden());

        // 3. Incorrect OTP increments attempt count
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "juan.delacruz@ua.edu.ph",
                                "otp", "000000",
                                "purpose", "REGISTRATION"
                        ))))
                .andExpect(status().isBadRequest());

        EmailVerification afterWrongAttempt = emailVerificationRepository.findById(storedOtp.getId()).orElseThrow();
        assertThat(afterWrongAttempt.getAttemptCount()).isEqualTo(1);

        // 4. Correct OTP verifies and activates account
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "juan.delacruz@ua.edu.ph",
                                "otp", otpCode,
                                "purpose", "REGISTRATION"
                        ))))
                .andExpect(status().isOk());

        // 5. Verified student logs in and receives JWT + dashboard route
        String studentJwt = loginAndExtractToken("juan.delacruz@ua.edu.ph", "StudentPass123", "/student");

        // 6. Student can access Student API but is denied Director/President/Faculty APIs
        mockMvc.perform(get("/api/student/overview").header("Authorization", "Bearer " + studentJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("STUDENT"));

        mockMvc.perform(get("/api/director/overview").header("Authorization", "Bearer " + studentJwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/president/overview").header("Authorization", "Bearer " + studentJwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/faculty/overview").header("Authorization", "Bearer " + studentJwt))
                .andExpect(status().isForbidden());

        // 7. Unauthenticated request is rejected with 401
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        // 8. Logout invalidates existing JWT via tokenVersion increment
        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + studentJwt))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + studentJwt))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsUnauthorizedStudentAndNonUniversityEmails() throws Exception {
        mockMvc.perform(post("/api/auth/register/student")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "studentNumber", "2024-9999",
                                "email", "student@gmail.com",
                                "fullName", "External User",
                                "password", "StudentPass123"
                        ))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/register/student")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "studentNumber", "2024-9999",
                                "email", "unknown@ua.edu.ph",
                                "fullName", "Unknown Student",
                                "password", "StudentPass123"
                        ))))
                .andExpect(status().isForbidden());
    }

    @Test
    void enforcesOtpExpirationCooldownAndMaxAttempts() throws Exception {
        User studentUser = new User("Maria Clara", "maria.clara@ua.edu.ph", passwordEncoder.encode("StudentPass123"), UserRole.STUDENT);
        studentUser.setEmailVerified(false);
        studentUser.setAccountStatus(AccountStatus.PENDING_VERIFICATION);
        studentUser = userRepository.save(studentUser);

        // Expired OTP check
        emailVerificationRepository.save(new EmailVerification(
                studentUser,
                studentUser.getEmail(),
                VerificationPurpose.REGISTRATION,
                otpHashUtil.hashOtp(studentUser.getEmail(), VerificationPurpose.REGISTRATION, "123456"),
                Instant.now().minusSeconds(10),
                5,
                Instant.now().minusSeconds(120)
        ));

        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "maria.clara@ua.edu.ph",
                                "otp", "123456",
                                "purpose", "REGISTRATION"
                        ))))
                .andExpect(status().isBadRequest());

        // Resend succeeds when cooldown elapsed, and immediate second resend hits cooldown (429)
        mockMvc.perform(post("/api/auth/resend-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "maria.clara@ua.edu.ph",
                                "purpose", "REGISTRATION"
                        ))))
                .andExpect(status().isOk());

        String freshOtp = extractLastSentOtp();

        mockMvc.perform(post("/api/auth/resend-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "maria.clara@ua.edu.ph",
                                "purpose", "REGISTRATION"
                        ))))
                .andExpect(status().isTooManyRequests());

        // 5 incorrect attempts invalidate the active OTP
        String wrongOtp = freshOtp.equals("999999") ? "888888" : "999999";
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/verify-email")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "email", "maria.clara@ua.edu.ph",
                                    "otp", wrongOtp,
                                    "purpose", "REGISTRATION"
                            ))))
                    .andExpect(status().isBadRequest());
        }

        // Now even the previously valid OTP is invalidated
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "maria.clara@ua.edu.ph",
                                "otp", freshOtp,
                                "purpose", "REGISTRATION"
                        ))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void directorCreatesFacultyAccountAndPasswordResetWorks() throws Exception {
        String directorJwt = loginAndExtractToken("director@ua.edu.ph", "DirectorPass123", "/director");

        mockMvc.perform(post("/api/director/faculty")
                        .header("Authorization", "Bearer " + directorJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Prof. Ana Santos",
                                "email", "ana.santos@ua.edu.ph",
                                "employeeId", "EMP-2026-01",
                                "departmentCollege", "CCS",
                                "designation", "Adviser",
                                "initialPassword", "FacultyPass123"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("ana.santos@ua.edu.ph"));

        String facultyOtp = extractLastSentOtp();

        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "ana.santos@ua.edu.ph",
                                "otp", facultyOtp,
                                "purpose", "REGISTRATION"
                        ))))
                .andExpect(status().isOk());

        String facultyJwt = loginAndExtractToken("ana.santos@ua.edu.ph", "FacultyPass123", "/faculty");
        mockMvc.perform(get("/api/faculty/overview").header("Authorization", "Bearer " + facultyJwt))
                .andExpect(status().isOk());

        // Password reset via verified email
        mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", "ana.santos@ua.edu.ph"))))
                .andExpect(status().isOk());

        String resetOtp = extractLastSentOtp();

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "ana.santos@ua.edu.ph",
                                "otp", resetOtp,
                                "newPassword", "NewFacultyPass456"
                        ))))
                .andExpect(status().isOk());

        // Old faculty JWT is invalidated after password reset
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + facultyJwt))
                .andExpect(status().isUnauthorized());

        // Login works with new password
        loginAndExtractToken("ana.santos@ua.edu.ph", "NewFacultyPass456", "/faculty");
        assertThat(auditLogRepository.findAllByActionTypeOrderByCreatedAtDesc(AuditActionType.PASSWORD_RESET)).isNotEmpty();
    }

    @Test
    void enforcesLoginLockoutAndRateLimiting() throws Exception {
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "email", "president@ua.edu.ph",
                                    "password", "WrongPass999"
                            ))))
                    .andExpect(status().isUnauthorized());
        }

        // 6th attempt triggers account lockout (423 Locked)
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "president@ua.edu.ph",
                                "password", "PresidentPass123"
                        ))))
                .andExpect(status().isLocked());

        // Reaching rate limit (>10 login calls in 1 minute) returns 429
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "email", "president@ua.edu.ph",
                                    "password", "PresidentPass123"
                            ))))
                    .andExpect(status().isLocked());
        }

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "president@ua.edu.ph",
                                "password", "PresidentPass123"
                        ))))
                .andExpect(status().isTooManyRequests());
    }

    private String loginAndExtractToken(String email, String password, String expectedDashboardPath) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", email,
                                "password", password
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dashboardPath").value(expectedDashboardPath))
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }

    private String extractLastSentOtp() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(javaMailSender, atLeastOnce()).send(captor.capture());
        SimpleMailMessage lastMessage = captor.getAllValues().get(captor.getAllValues().size() - 1);
        Matcher matcher = OTP_PATTERN.matcher(lastMessage.getText());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }
}
