package edu.ua.parentconsent.service;

import edu.ua.parentconsent.dto.auth.MessageResponse;
import edu.ua.parentconsent.dto.auth.UserSummaryDto;
import edu.ua.parentconsent.dto.director.CreateFacultyRequest;
import edu.ua.parentconsent.dto.director.CreateSectionRequest;
import edu.ua.parentconsent.dto.director.CreateStudentRecordRequest;
import edu.ua.parentconsent.dto.director.FacultySummaryDto;
import edu.ua.parentconsent.dto.director.SectionSummaryDto;
import edu.ua.parentconsent.dto.director.StudentRecordDto;
import edu.ua.parentconsent.dto.director.UpdateAccountStatusRequest;
import edu.ua.parentconsent.entity.Faculty;
import edu.ua.parentconsent.entity.Section;
import edu.ua.parentconsent.entity.Student;
import edu.ua.parentconsent.entity.User;
import edu.ua.parentconsent.entity.enums.AccountStatus;
import edu.ua.parentconsent.entity.enums.AuditActionType;
import edu.ua.parentconsent.entity.enums.UserRole;
import edu.ua.parentconsent.entity.enums.VerificationPurpose;
import edu.ua.parentconsent.entity.enums.VerificationPurpose;
import edu.ua.parentconsent.exception.ApiException;
import edu.ua.parentconsent.repository.FacultyRepository;
import edu.ua.parentconsent.repository.SectionRepository;
import edu.ua.parentconsent.repository.StudentRepository;
import edu.ua.parentconsent.repository.UserRepository;
import edu.ua.parentconsent.security.CustomUserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Provides Director-only account and university record management:
 * creating Faculty accounts, managing academic sections, and managing authorized student records.
 */
@Service
public class DirectorAccountService {

    private final UserRepository userRepository;
    private final FacultyRepository facultyRepository;
    private final SectionRepository sectionRepository;
    private final StudentRepository studentRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final EmailVerificationService emailVerificationService;
    private final AuditLogService auditLogService;

    public DirectorAccountService(
            UserRepository userRepository,
            FacultyRepository facultyRepository,
            SectionRepository sectionRepository,
            StudentRepository studentRepository,
            PasswordEncoder passwordEncoder,
            AuthService authService,
            EmailVerificationService emailVerificationService,
            AuditLogService auditLogService
    ) {
        this.userRepository = userRepository;
        this.facultyRepository = facultyRepository;
        this.sectionRepository = sectionRepository;
        this.studentRepository = studentRepository;
        this.passwordEncoder = passwordEncoder;
        this.authService = authService;
        this.emailVerificationService = emailVerificationService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public FacultySummaryDto createFacultyAccount(
            CreateFacultyRequest request,
            CustomUserPrincipal directorPrincipal,
            String ipAddress
    ) {
        String normalizedEmail = request.email().trim().toLowerCase();
        authService.validateUniversityEmail(normalizedEmail);

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists.");
        }
        if (facultyRepository.existsByEmployeeIdIgnoreCase(request.employeeId().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "A faculty profile with this employee ID already exists.");
        }

        User directorUser = userRepository.findById(directorPrincipal.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Director account not found."));

        User facultyUser = new User(
                request.fullName().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.initialPassword()),
                UserRole.FACULTY
        );
        facultyUser.setEmailVerified(false);
        facultyUser.setAccountStatus(AccountStatus.PENDING_VERIFICATION);
        facultyUser = userRepository.save(facultyUser);

        Faculty faculty = new Faculty(
                facultyUser,
                request.employeeId().trim(),
                request.departmentCollege().trim(),
                request.designation() != null ? request.designation().trim() : "Faculty Adviser",
                directorUser
        );
        faculty = facultyRepository.save(faculty);

        emailVerificationService.issueAndSendOtp(facultyUser, VerificationPurpose.REGISTRATION, false, ipAddress);

        auditLogService.recordForUser(
                directorUser,
                AuditActionType.ACCOUNT_CREATED,
                "Faculty",
                faculty.getId(),
                "Director created Faculty account for " + normalizedEmail,
                ipAddress
        );

        return toFacultySummary(faculty);
    }

    @Transactional(readOnly = true)
    public List<FacultySummaryDto> listFaculty() {
        return facultyRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toFacultySummary)
                .toList();
    }

    @Transactional
    public SectionSummaryDto createSection(CreateSectionRequest request) {
        String dept = request.departmentCollege().trim();
        String year = request.yearLevel().trim();
        String sectionName = request.sectionName().trim();
        String academicYear = request.academicYear().trim();

        sectionRepository.findByDepartmentCollegeAndYearLevelAndSectionNameAndAcademicYear(
                dept, year, sectionName, academicYear
        ).ifPresent(existing -> {
            throw new ApiException(HttpStatus.CONFLICT, "This academic section already exists.");
        });

        Section section = sectionRepository.save(new Section(
                dept,
                request.program().trim(),
                year,
                sectionName,
                academicYear
        ));
        return toSectionSummary(section);
    }

    @Transactional(readOnly = true)
    public List<SectionSummaryDto> listSections() {
        return sectionRepository.findAllByActiveTrueOrderByDepartmentCollegeAscYearLevelAscSectionNameAsc()
                .stream()
                .map(this::toSectionSummary)
                .toList();
    }

    @Transactional
    public StudentRecordDto createStudentRecord(CreateStudentRecordRequest request) {
        String studentNumber = request.studentNumber().trim();
        String officialEmail = request.officialEmail().trim().toLowerCase();
        authService.validateUniversityEmail(officialEmail);

        if (studentRepository.existsByStudentNumberIgnoreCase(studentNumber)) {
            throw new ApiException(HttpStatus.CONFLICT, "A student record with this student number already exists.");
        }
        if (studentRepository.findByOfficialEmailIgnoreCase(officialEmail).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "A student record with this email already exists.");
        }

        Section section = sectionRepository.findById(request.sectionId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Academic section not found."));

        Student student = studentRepository.save(new Student(
                studentNumber,
                officialEmail,
                request.firstName().trim(),
                request.middleName() != null ? request.middleName().trim() : null,
                request.lastName().trim(),
                section,
                request.departmentCollege().trim()
        ));
        return toStudentRecordDto(student);
    }

    @Transactional(readOnly = true)
    public List<StudentRecordDto> listStudentRecords() {
        return studentRepository.findAllByAuthorizedRecordTrueOrderByLastNameAscFirstNameAsc()
                .stream()
                .map(this::toStudentRecordDto)
                .toList();
    }

    @Transactional
    public UserSummaryDto updateManagedAccountStatus(Long userId, UpdateAccountStatusRequest request) {
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User account not found."));

        if (target.getRole() == UserRole.DIRECTOR || target.getRole() == UserRole.PRESIDENT) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Director and President accounts can only be managed by authorized university IT personnel."
            );
        }
        if (request.accountStatus() == AccountStatus.ACTIVE && !target.isEmailVerified()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot activate an account whose email has not been verified."
            );
        }

        target.setAccountStatus(request.accountStatus());
        if (request.accountStatus() != AccountStatus.ACTIVE) {
            target.setTokenVersion(target.getTokenVersion() + 1);
        }
        target = userRepository.save(target);
        return authService.toUserSummary(target);
    }

    @Transactional
    public MessageResponse resendFacultyVerificationOtp(Long userId, String ipAddress) {
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Faculty account not found."));
        if (target.getRole() != UserRole.FACULTY) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "OTP resend from this panel is restricted to Faculty accounts.");
        }
        if (target.isEmailVerified()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This Faculty account's email is already verified.");
        }
        emailVerificationService.issueAndSendOtp(target, VerificationPurpose.REGISTRATION, true, ipAddress);
        return new MessageResponse("A new verification OTP has been sent to " + target.getEmail() + ".");
    }

    private FacultySummaryDto toFacultySummary(Faculty faculty) {
        User user = faculty.getUser();
        return new FacultySummaryDto(
                faculty.getId(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                faculty.getEmployeeId(),
                faculty.getDepartmentCollege(),
                faculty.getDesignation(),
                user.getAccountStatus(),
                user.isEmailVerified(),
                user.getCreatedAt()
        );
    }

    private SectionSummaryDto toSectionSummary(Section section) {
        return new SectionSummaryDto(
                section.getId(),
                section.getDepartmentCollege(),
                section.getProgram(),
                section.getYearLevel(),
                section.getSectionName(),
                section.getAcademicYear(),
                section.isActive()
        );
    }

    private StudentRecordDto toStudentRecordDto(Student student) {
        User user = student.getUser();
        Section section = student.getSection();
        return new StudentRecordDto(
                student.getId(),
                user != null ? user.getId() : null,
                student.getStudentNumber(),
                student.getOfficialEmail(),
                student.getFullName(),
                student.getDepartmentCollege(),
                section.getId(),
                section.getYearLevel(),
                section.getSectionName(),
                student.isAuthorizedRecord(),
                user != null,
                user != null && user.isEmailVerified(),
                user != null ? user.getAccountStatus() : null
        );
    }
}
