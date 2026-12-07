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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * Join entity assigning an authorized student to a consent form.
 */
@Entity
@Table(
        name = "consent_form_students",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_cfs_form_student", columnNames = {"consent_form_id", "student_id"})
        },
        indexes = {
                @Index(name = "idx_cfs_form", columnList = "consent_form_id"),
                @Index(name = "idx_cfs_student", columnList = "student_id")
        }
)
public class ConsentFormStudent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "consent_form_id", nullable = false, foreignKey = @ForeignKey(name = "fk_cfs_consent_form"))
    private ConsentForm consentForm;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, foreignKey = @ForeignKey(name = "fk_cfs_student"))
    private Student student;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private Instant assignedAt;

    protected ConsentFormStudent() {
    }

    public ConsentFormStudent(ConsentForm consentForm, Student student) {
        this.consentForm = consentForm;
        this.student = student;
    }

    @PrePersist
    protected void onCreate() {
        this.assignedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public ConsentForm getConsentForm() {
        return consentForm;
    }

    public Student getStudent() {
        return student;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }
}
