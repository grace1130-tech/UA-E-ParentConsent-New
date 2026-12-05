package edu.ua.parentconsent.repository;

import edu.ua.parentconsent.entity.ConsentApproval;
import edu.ua.parentconsent.entity.enums.ApprovalAction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConsentApprovalRepository extends JpaRepository<ConsentApproval, Long> {

    List<ConsentApproval> findAllByConsentFormIdOrderByActedAtAsc(Long consentFormId);

    Optional<ConsentApproval> findTopByConsentFormIdAndActionOrderByActedAtDesc(
            Long consentFormId,
            ApprovalAction action
    );
}
