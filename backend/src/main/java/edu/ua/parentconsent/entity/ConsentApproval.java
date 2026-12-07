package edu.ua.parentconsent.entity;

import edu.ua.parentconsent.entity.enums.ApprovalAction;
import edu.ua.parentconsent.entity.enums.UserRole;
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
 * Immutable approval history entry recording Faculty submission,
 * President approval/rejection, and Director "Noted by" acknowledgment.
 */
@Entity
@Table(
        name = "consent_approvals",
        indexes = {
                @Index(name = "idx_consent_approvals_form", columnList = "consent_form_id, acted_at"),
                @Index(name = "idx_consent_approvals_actor", columnList = "actor_user_id")
        }
)
public class ConsentApproval {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "consent_form_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_consent_approvals_form")
    )
    private ConsentForm consentForm;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "actor_user_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_consent_approvals_actor")
    )
    private User actorUser;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_role", nullable = false, length = 20)
    private UserRole actorRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 30)
    private ApprovalAction action;

    @Column(name = "comments", columnDefinition = "TEXT")
    private String comments;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "signature_id", foreignKey = @ForeignKey(name = "fk_consent_approvals_signature"))
    private ElectronicSignature signature;

    @Column(name = "acted_at", nullable = false, updatable = false)
    private Instant actedAt;

    protected ConsentApproval() {
    }

    public ConsentApproval(
            ConsentForm consentForm,
            User actorUser,
            UserRole actorRole,
            ApprovalAction action,
            String comments,
            ElectronicSignature signature
    ) {
        this.consentForm = consentForm;
        this.actorUser = actorUser;
        this.actorRole = actorRole;
        this.action = action;
        this.comments = comments;
        this.signature = signature;
    }

    @PrePersist
    protected void onCreate() {
        this.actedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public ConsentForm getConsentForm() {
        return consentForm;
    }

    public User getActorUser() {
        return actorUser;
    }

    public UserRole getActorRole() {
        return actorRole;
    }

    public ApprovalAction getAction() {
        return action;
    }

    public String getComments() {
        return comments;
    }

    public ElectronicSignature getSignature() {
        return signature;
    }

    public Instant getActedAt() {
        return actedAt;
    }
}
