package edu.ua.parentconsent.entity;

import edu.ua.parentconsent.entity.enums.ConsentFormStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Represents a University of the Assumption Parent Consent Slip created by Faculty.
 */
@Entity
@Table(
        name = "consent_forms",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_consent_forms_control_number", columnNames = "control_number")
        },
        indexes = {
                @Index(name = "idx_consent_forms_status", columnList = "status"),
                @Index(name = "idx_consent_forms_faculty", columnList = "created_by_faculty_id"),
                @Index(name = "idx_consent_forms_activity_date", columnList = "activity_date")
        }
)
public class ConsentForm extends BaseTimestampedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "control_number", nullable = false, length = 40)
    private String controlNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "created_by_faculty_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_consent_forms_faculty")
    )
    private Faculty createdByFaculty;

    @Column(name = "adviser_name", nullable = false, length = 150)
    private String adviserName;

    @Column(name = "faculty_in_charge", nullable = false, length = 150)
    private String facultyInCharge;

    @Column(name = "activity_title", nullable = false, length = 200)
    private String activityTitle;

    @Column(name = "activity_description", nullable = false, columnDefinition = "TEXT")
    private String activityDescription;

    @Column(name = "activity_date", nullable = false)
    private LocalDate activityDate;

    @Column(name = "activity_time", nullable = false, length = 80)
    private String activityTime;

    @Column(name = "attire", nullable = false, length = 120)
    private String attire;

    @Column(name = "venue", nullable = false, length = 200)
    private String venue;

    @Column(name = "department_college", nullable = false, length = 120)
    private String departmentCollege;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private ConsentFormStatus status = ConsentFormStatus.DRAFT;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "president_decided_at")
    private Instant presidentDecidedAt;

    @Column(name = "director_noted_at")
    private Instant directorNotedAt;

    protected ConsentForm() {
    }

    public ConsentForm(
            String controlNumber,
            Faculty createdByFaculty,
            String adviserName,
            String facultyInCharge,
            String activityTitle,
            String activityDescription,
            LocalDate activityDate,
            String activityTime,
            String attire,
            String venue,
            String departmentCollege
    ) {
        this.controlNumber = controlNumber;
        this.createdByFaculty = createdByFaculty;
        this.adviserName = adviserName;
        this.facultyInCharge = facultyInCharge;
        this.activityTitle = activityTitle;
        this.activityDescription = activityDescription;
        this.activityDate = activityDate;
        this.activityTime = activityTime;
        this.attire = attire;
        this.venue = venue;
        this.departmentCollege = departmentCollege;
    }

    public Long getId() {
        return id;
    }

    public String getControlNumber() {
        return controlNumber;
    }

    public void setControlNumber(String controlNumber) {
        this.controlNumber = controlNumber;
    }

    public Faculty getCreatedByFaculty() {
        return createdByFaculty;
    }

    public void setCreatedByFaculty(Faculty createdByFaculty) {
        this.createdByFaculty = createdByFaculty;
    }

    public String getAdviserName() {
        return adviserName;
    }

    public void setAdviserName(String adviserName) {
        this.adviserName = adviserName;
    }

    public String getFacultyInCharge() {
        return facultyInCharge;
    }

    public void setFacultyInCharge(String facultyInCharge) {
        this.facultyInCharge = facultyInCharge;
    }

    public String getActivityTitle() {
        return activityTitle;
    }

    public void setActivityTitle(String activityTitle) {
        this.activityTitle = activityTitle;
    }

    public String getActivityDescription() {
        return activityDescription;
    }

    public void setActivityDescription(String activityDescription) {
        this.activityDescription = activityDescription;
    }

    public LocalDate getActivityDate() {
        return activityDate;
    }

    public void setActivityDate(LocalDate activityDate) {
        this.activityDate = activityDate;
    }

    public String getActivityTime() {
        return activityTime;
    }

    public void setActivityTime(String activityTime) {
        this.activityTime = activityTime;
    }

    public String getAttire() {
        return attire;
    }

    public void setAttire(String attire) {
        this.attire = attire;
    }

    public String getVenue() {
        return venue;
    }

    public void setVenue(String venue) {
        this.venue = venue;
    }

    public String getDepartmentCollege() {
        return departmentCollege;
    }

    public void setDepartmentCollege(String departmentCollege) {
        this.departmentCollege = departmentCollege;
    }

    public ConsentFormStatus getStatus() {
        return status;
    }

    public void setStatus(ConsentFormStatus status) {
        this.status = status;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(Instant submittedAt) {
        this.submittedAt = submittedAt;
    }

    public Instant getPresidentDecidedAt() {
        return presidentDecidedAt;
    }

    public void setPresidentDecidedAt(Instant presidentDecidedAt) {
        this.presidentDecidedAt = presidentDecidedAt;
    }

    public Instant getDirectorNotedAt() {
        return directorNotedAt;
    }

    public void setDirectorNotedAt(Instant directorNotedAt) {
        this.directorNotedAt = directorNotedAt;
    }
}
