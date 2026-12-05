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

import java.time.Instant;

/**
 * Stores an assigned student's encrypted electronic signature and acknowledgment
 * for an approved consent form, kept separate from Parent/Guardian consent responses.
 */
@Entity
@Table(
        name = "student_consent_signatures",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_scs_form_student", columnNames = "consent_form_student_id"),
                @UniqueConstraint(name = "uk_scs_signature", columnNames = "signature_id")
        },
        indexes = {
                @Index(name = "idx_scs_student", columnList = "student_id")
        }
)
public class StudentConsentSignature extends BaseTimestampedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "consent_form_student_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_scs_consent_form_student")
    )
    private ConsentFormStudent consentFormStudent;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "student_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_scs_student")
    )
    private Student student;

    @Column(name = "student_printed_name_encrypted", nullable = false, columnDefinition = "TEXT")
    private String studentPrintedNameEncrypted;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "signature_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_scs_signature")
    )
    private ElectronicSignature signature;

    @Column(name = "acknowledgment_accepted", nullable = false)
    private boolean acknowledgmentAccepted = false;

    @Column(name = "signed_at", nullable = false)
    private Instant signedAt;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    protected StudentConsentSignature() {
    }

    public StudentConsentSignature(
            ConsentFormStudent consentFormStudent,
            Student student,
            String studentPrintedNameEncrypted,
            ElectronicSignature signature,
            boolean acknowledgmentAccepted,
            Instant signedAt,
            String ipAddress
    ) {
        this.consentFormStudent = consentFormStudent;
        this.student = student;
        this.studentPrintedNameEncrypted = studentPrintedNameEncrypted;
        this.signature = signature;
        this.acknowledgmentAccepted = acknowledgmentAccepted;
        this.signedAt = signedAt;
        this.ipAddress = ipAddress;
    }

    public Long getId() {
        return id;
    }

    public ConsentFormStudent getConsentFormStudent() {
        return consentFormStudent;
    }

    public Student getStudent() {
        return student;
    }

    public String getStudentPrintedNameEncrypted() {
        return studentPrintedNameEncrypted;
    }

    public ElectronicSignature getSignature() {
        return signature;
    }

    public boolean isAcknowledgmentAccepted() {
        return acknowledgmentAccepted;
    }

    public Instant getSignedAt() {
        return signedAt;
    }

    public String getIpAddress() {
        return ipAddress;
    }
}
