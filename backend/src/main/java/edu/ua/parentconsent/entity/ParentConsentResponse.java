package edu.ua.parentconsent.entity;

import edu.ua.parentconsent.entity.enums.ParentDecision;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * Stores the parent/guardian consent decision and encrypted printed name/signature
 * for an assigned student's consent slip.
 */
@Entity
@Table(
        name = "parent_consent_responses",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_pcr_form_student", columnNames = "consent_form_student_id"),
                @UniqueConstraint(name = "uk_pcr_signature", columnNames = "signature_id")
        },
        indexes = {
                @Index(name = "idx_pcr_decision", columnList = "decision")
        }
)
public class ParentConsentResponse extends BaseTimestampedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "consent_form_student_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_pcr_consent_form_student")
    )
    private ConsentFormStudent consentFormStudent;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false, length = 20)
    private ParentDecision decision;

    @Column(name = "parent_printed_name_encrypted", nullable = false, columnDefinition = "TEXT")
    private String parentPrintedNameEncrypted;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "signature_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_pcr_signature")
    )
    private ElectronicSignature signature;

    @Column(name = "attestation_accepted", nullable = false)
    private boolean attestationAccepted = false;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    protected ParentConsentResponse() {
    }

    public ParentConsentResponse(
            ConsentFormStudent consentFormStudent,
            ParentDecision decision,
            String parentPrintedNameEncrypted,
            ElectronicSignature signature,
            boolean attestationAccepted,
            Instant submittedAt,
            String ipAddress
    ) {
        this.consentFormStudent = consentFormStudent;
        this.decision = decision;
        this.parentPrintedNameEncrypted = parentPrintedNameEncrypted;
        this.signature = signature;
        this.attestationAccepted = attestationAccepted;
        this.submittedAt = submittedAt;
        this.ipAddress = ipAddress;
    }

    public Long getId() {
        return id;
    }

    public ConsentFormStudent getConsentFormStudent() {
        return consentFormStudent;
    }

    public ParentDecision getDecision() {
        return decision;
    }

    public String getParentPrintedNameEncrypted() {
        return parentPrintedNameEncrypted;
    }

    public ElectronicSignature getSignature() {
        return signature;
    }

    public boolean isAttestationAccepted() {
        return attestationAccepted;
    }

    public Instant getSubmittedAt() {
        return submittedAt;
    }

    public String getIpAddress() {
        return ipAddress;
    }
}
