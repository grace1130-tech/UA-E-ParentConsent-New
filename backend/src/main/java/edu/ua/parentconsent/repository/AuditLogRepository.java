package edu.ua.parentconsent.repository;

import edu.ua.parentconsent.entity.AuditLog;
import edu.ua.parentconsent.entity.enums.AuditActionType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findTop100ByOrderByCreatedAtDesc();

    List<AuditLog> findAllByActionTypeOrderByCreatedAtDesc(AuditActionType actionType);

    List<AuditLog> findAllByActorUserIdOrderByCreatedAtDesc(Long actorUserId);
}
