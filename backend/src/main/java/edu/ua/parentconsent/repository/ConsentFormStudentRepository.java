package edu.ua.parentconsent.repository;

import edu.ua.parentconsent.entity.ConsentFormStudent;
import edu.ua.parentconsent.entity.enums.ConsentFormStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConsentFormStudentRepository extends JpaRepository<ConsentFormStudent, Long> {

    List<ConsentFormStudent> findAllByConsentFormId(Long consentFormId);

    List<ConsentFormStudent> findAllByStudentIdAndConsentFormStatusOrderByAssignedAtDesc(
            Long studentId,
            ConsentFormStatus status
    );

    Optional<ConsentFormStudent> findByConsentFormIdAndStudentId(Long consentFormId, Long studentId);

    boolean existsByConsentFormIdAndStudentId(Long consentFormId, Long studentId);

    void deleteAllByConsentFormId(Long consentFormId);
}
