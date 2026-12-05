package edu.ua.parentconsent.repository;

import edu.ua.parentconsent.entity.ParentConsentResponse;
import edu.ua.parentconsent.entity.enums.ParentDecision;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ParentConsentResponseRepository extends JpaRepository<ParentConsentResponse, Long> {

    Optional<ParentConsentResponse> findByConsentFormStudentId(Long consentFormStudentId);

    boolean existsByConsentFormStudentId(Long consentFormStudentId);

    List<ParentConsentResponse> findAllByConsentFormStudentConsentFormId(Long consentFormId);

    long countByDecision(ParentDecision decision);
}
