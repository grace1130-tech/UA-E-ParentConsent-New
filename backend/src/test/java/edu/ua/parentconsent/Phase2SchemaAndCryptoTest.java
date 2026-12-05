package edu.ua.parentconsent;

import edu.ua.parentconsent.entity.AuditLog;
import edu.ua.parentconsent.entity.ConsentApproval;
import edu.ua.parentconsent.entity.ConsentForm;
import edu.ua.parentconsent.entity.ConsentFormStudent;
import edu.ua.parentconsent.entity.ElectronicSignature;
import edu.ua.parentconsent.entity.EmailVerification;
import edu.ua.parentconsent.entity.Faculty;
import edu.ua.parentconsent.entity.ParentConsentResponse;
import edu.ua.parentconsent.entity.Section;
import edu.ua.parentconsent.entity.Student;
import edu.ua.parentconsent.entity.User;
import edu.ua.parentconsent.entity.enums.ApprovalAction;
import edu.ua.parentconsent.entity.enums.AuditActionType;
import edu.ua.parentconsent.entity.enums.ConsentFormStatus;
import edu.ua.parentconsent.entity.enums.ParentDecision;
import edu.ua.parentconsent.entity.enums.SignerRole;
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
import edu.ua.parentconsent.util.AesGcmEncryptionUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
@Import(AesGcmEncryptionUtil.class)
class Phase2SchemaAndCryptoTest {

    @Autowired private UserRepository userRepository;
    @Autowired private SectionRepository sectionRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private FacultyRepository facultyRepository;
    @Autowired private EmailVerificationRepository emailVerificationRepository;
    @Autowired private ConsentFormRepository consentFormRepository;
    @Autowired private ConsentFormStudentRepository consentFormStudentRepository;
    @Autowired private ElectronicSignatureRepository electronicSignatureRepository;
    @Autowired private ConsentApprovalRepository consentApprovalRepository;
    @Autowired private ParentConsentResponseRepository parentConsentResponseRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private AesGcmEncryptionUtil aesUtil;

    @Test
    void persistsAllElevenEntitiesAndEnforcesRelationships() {
        User director = userRepository.save(new User("SDO Director", "director@ua.edu.ph", "bcrypt_hash_1", UserRole.DIRECTOR));
        User facultyUser = userRepository.save(new User("Prof. Ana Santos", "ana.santos@ua.edu.ph", "bcrypt_hash_2", UserRole.FACULTY));
        User studentUser = userRepository.save(new User("Juan Dela Cruz", "juan.delacruz@ua.edu.ph", "bcrypt_hash_3", UserRole.STUDENT));

        Section section = sectionRepository.save(new Section("CCS", "BSIT", "3rd Year", "IT-3A", "2026-2027"));
        Student student = new Student("2024-0001", "juan.delacruz@ua.edu.ph", "Juan", null, "Dela Cruz", section, "CCS");
        student.setUser(studentUser);
        student = studentRepository.save(student);

        Faculty faculty = facultyRepository.save(new Faculty(facultyUser, "EMP-1001", "CCS", "Class Adviser", director));

        EmailVerification otp = emailVerificationRepository.save(new EmailVerification(
                studentUser,
                studentUser.getEmail(),
                VerificationPurpose.REGISTRATION,
                "hashed-otp-value",
                Instant.now().plusSeconds(300),
                5,
                Instant.now()
        ));

        ConsentForm form = new ConsentForm(
                "UA-PC-2026-0001",
                faculty,
                "Prof. Ana Santos",
                "Prof. Ana Santos",
                "IT Industry Immersion",
                "Educational tour and seminar.",
                LocalDate.of(2026, 12, 15),
                "8:00 AM - 4:00 PM",
                "UA Uniform",
                "Clark Freeport Zone",
                "CCS"
        );
        form.setStatus(ConsentFormStatus.APPROVED_FOR_PARENTS);
        form = consentFormRepository.save(form);

        ConsentFormStudent cfs = consentFormStudentRepository.save(new ConsentFormStudent(form, student));

        ElectronicSignature facultySig = electronicSignatureRepository.save(new ElectronicSignature(
                facultyUser,
                SignerRole.FACULTY,
                aesUtil.encrypt("Prof. Ana Santos"),
                aesUtil.encrypt("data:image/png;base64,FACULTY_SIG"),
                "127.0.0.1"
        ));

        ConsentApproval approval = consentApprovalRepository.save(new ConsentApproval(
                form,
                facultyUser,
                UserRole.FACULTY,
                ApprovalAction.SUBMITTED,
                null,
                facultySig
        ));

        ElectronicSignature parentSig = electronicSignatureRepository.save(new ElectronicSignature(
                null,
                SignerRole.PARENT,
                aesUtil.encrypt("Maria Dela Cruz"),
                aesUtil.encrypt("data:image/png;base64,PARENT_SIG"),
                "127.0.0.1"
        ));

        ParentConsentResponse parentResponse = parentConsentResponseRepository.save(new ParentConsentResponse(
                cfs,
                ParentDecision.ALLOWED,
                aesUtil.encrypt("Maria Dela Cruz"),
                parentSig,
                true,
                Instant.now(),
                "127.0.0.1"
        ));

        AuditLog audit = auditLogRepository.save(new AuditLog(
                facultyUser,
                facultyUser.getEmail(),
                UserRole.FACULTY,
                AuditActionType.CONSENT_FORM_CREATED,
                "ConsentForm",
                form.getId(),
                "Created form UA-PC-2026-0001",
                "127.0.0.1"
        ));

        assertThat(otp.getId()).isNotNull();
        assertThat(approval.getId()).isNotNull();
        assertThat(parentResponse.getId()).isNotNull();
        assertThat(audit.getId()).isNotNull();
        assertThat(aesUtil.decrypt(parentResponse.getParentPrintedNameEncrypted())).isEqualTo("Maria Dela Cruz");
        assertThat(consentFormStudentRepository.existsByConsentFormIdAndStudentId(form.getId(), student.getId())).isTrue();
    }

    @Test
    void enforcesUniqueStudentNumberConstraint() {
        Section section = sectionRepository.save(new Section("CCS", "BSCS", "2nd Year", "CS-2A", "2026-2027"));
        studentRepository.save(new Student("2024-9999", "s1@ua.edu.ph", "A", null, "One", section, "CCS"));

        assertThatThrownBy(() -> studentRepository.saveAndFlush(
                new Student("2024-9999", "s2@ua.edu.ph", "B", null, "Two", section, "CCS")
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aesEncryptionUsesUniqueRandomIvPerCall() {
        String firstCiphertext = aesUtil.encrypt("Maria Dela Cruz");
        String secondCiphertext = aesUtil.encrypt("Maria Dela Cruz");

        assertThat(firstCiphertext).isNotEqualTo(secondCiphertext);
        assertThat(aesUtil.decrypt(firstCiphertext)).isEqualTo("Maria Dela Cruz");
        assertThat(aesUtil.decrypt(secondCiphertext)).isEqualTo("Maria Dela Cruz");
    }
}
