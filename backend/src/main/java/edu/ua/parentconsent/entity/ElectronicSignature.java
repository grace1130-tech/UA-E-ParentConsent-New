package edu.ua.parentconsent.entity;

import edu.ua.parentconsent.entity.enums.SignerRole;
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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Stores AES-256-GCM encrypted electronic signature images and printed names
 * for Faculty, President, Director, and Parent/Guardian signatories.
 */
@Entity
@Table(
        name = "electronic_signatures",
        indexes = {
                @Index(name = "idx_electronic_signatures_user", columnList = "signer_user_id"),
                @Index(name = "idx_electronic_signatures_role", columnList = "signer_role")
        }
)
public class ElectronicSignature {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "signer_user_id", foreignKey = @ForeignKey(name = "fk_electronic_signatures_user"))
    private User signerUser;

    @Enumerated(EnumType.STRING)
    @Column(name = "signer_role", nullable = false, length = 20)
    private SignerRole signerRole;

    @Column(name = "signer_printed_name_encrypted", nullable = false, columnDefinition = "TEXT")
    private String signerPrintedNameEncrypted;

    @Column(name = "signature_image_encrypted", nullable = false, columnDefinition = "TEXT")
    private String signatureImageEncrypted;

    @Column(name = "signed_at", nullable = false, updatable = false)
    private Instant signedAt;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    protected ElectronicSignature() {
    }

    public ElectronicSignature(
            User signerUser,
            SignerRole signerRole,
            String signerPrintedNameEncrypted,
            String signatureImageEncrypted,
            String ipAddress
    ) {
        this.signerUser = signerUser;
        this.signerRole = signerRole;
        this.signerPrintedNameEncrypted = signerPrintedNameEncrypted;
        this.signatureImageEncrypted = signatureImageEncrypted;
        this.ipAddress = ipAddress;
    }

    @PrePersist
    protected void onCreate() {
        this.signedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public User getSignerUser() {
        return signerUser;
    }

    public SignerRole getSignerRole() {
        return signerRole;
    }

    public String getSignerPrintedNameEncrypted() {
        return signerPrintedNameEncrypted;
    }

    public String getSignatureImageEncrypted() {
        return signatureImageEncrypted;
    }

    public Instant getSignedAt() {
        return signedAt;
    }

    public String getIpAddress() {
        return ipAddress;
    }
}
