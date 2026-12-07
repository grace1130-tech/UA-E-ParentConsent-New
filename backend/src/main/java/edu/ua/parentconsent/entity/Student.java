package edu.ua.parentconsent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Authorized university student record. Exists before a student registers;
 * user_id is linked once the student claims and verifies their account.
 */
@Entity
@Table(
        name = "students",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_students_number", columnNames = "student_number"),
                @UniqueConstraint(name = "uk_students_official_email", columnNames = "official_email"),
                @UniqueConstraint(name = "uk_students_user", columnNames = "user_id")
        },
        indexes = {
                @Index(name = "idx_students_section", columnList = "section_id"),
                @Index(name = "idx_students_department", columnList = "department_college")
        }
)
public class Student extends BaseTimestampedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", foreignKey = @ForeignKey(name = "fk_students_user"))
    private User user;

    @Column(name = "student_number", nullable = false, length = 40)
    private String studentNumber;

    @Column(name = "official_email", nullable = false, length = 150)
    private String officialEmail;

    @Column(name = "first_name", nullable = false, length = 80)
    private String firstName;

    @Column(name = "middle_name", length = 80)
    private String middleName;

    @Column(name = "last_name", nullable = false, length = 80)
    private String lastName;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "section_id", nullable = false, foreignKey = @ForeignKey(name = "fk_students_section"))
    private Section section;

    @Column(name = "department_college", nullable = false, length = 120)
    private String departmentCollege;

    @Column(name = "is_authorized_record", nullable = false)
    private boolean authorizedRecord = true;

    protected Student() {
    }

    public Student(
            String studentNumber,
            String officialEmail,
            String firstName,
            String middleName,
            String lastName,
            Section section,
            String departmentCollege
    ) {
        this.studentNumber = studentNumber;
        this.officialEmail = officialEmail;
        this.firstName = firstName;
        this.middleName = middleName;
        this.lastName = lastName;
        this.section = section;
        this.departmentCollege = departmentCollege;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getStudentNumber() {
        return studentNumber;
    }

    public void setStudentNumber(String studentNumber) {
        this.studentNumber = studentNumber;
    }

    public String getOfficialEmail() {
        return officialEmail;
    }

    public void setOfficialEmail(String officialEmail) {
        this.officialEmail = officialEmail;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getMiddleName() {
        return middleName;
    }

    public void setMiddleName(String middleName) {
        this.middleName = middleName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public Section getSection() {
        return section;
    }

    public void setSection(Section section) {
        this.section = section;
    }

    public String getDepartmentCollege() {
        return departmentCollege;
    }

    public void setDepartmentCollege(String departmentCollege) {
        this.departmentCollege = departmentCollege;
    }

    public boolean isAuthorizedRecord() {
        return authorizedRecord;
    }

    public void setAuthorizedRecord(boolean authorizedRecord) {
        this.authorizedRecord = authorizedRecord;
    }

    public String getFullName() {
        if (middleName == null || middleName.isBlank()) {
            return firstName + " " + lastName;
        }
        return firstName + " " + middleName + " " + lastName;
    }
}
