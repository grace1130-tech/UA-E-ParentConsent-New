package edu.ua.parentconsent.service;

import edu.ua.parentconsent.entity.AuditLog;
import edu.ua.parentconsent.entity.User;
import edu.ua.parentconsent.entity.enums.AuditActionType;
import edu.ua.parentconsent.entity.enums.UserRole;
import edu.ua.parentconsent.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists immutable audit trail records without storing sensitive credentials or OTP values.
 */
@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(
            User actorUser,
            String actorEmail,
            UserRole actorRole,
            AuditActionType actionType,
            String targetEntity,
            Long targetId,
            String details,
            String ipAddress
    ) {
        AuditLog entry = new AuditLog(
                actorUser,
                actorEmail,
                actorRole,
                actionType,
                targetEntity,
                targetId,
                details,
                ipAddress
        );
        auditLogRepository.save(entry);
    }

    @Transactional
    public void recordForUser(
            User actor,
            AuditActionType actionType,
            String targetEntity,
            Long targetId,
            String details,
            String ipAddress
    ) {
        record(
                actor,
                actor != null ? actor.getEmail() : null,
                actor != null ? actor.getRole() : null,
                actionType,
                targetEntity,
                targetId,
                details,
                ipAddress
        );
    }
}
