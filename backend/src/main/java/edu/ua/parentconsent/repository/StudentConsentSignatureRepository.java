package edu.ua.parentconsent.repository;

import edu.ua.parentconsent.entity.StudentConsentSignature;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StudentConsentSignatureRepository extends JpaRepository<StudentConsentSignature, Long> {

    Optional<StudentConsentSignature> findByConsentFormStudentId(Long consentFormStudentId);

    boolean existsByConsentFormStudentId(Long consentFormStudentId);

    List<StudentConsentSignature> findAllByConsentFormStudentConsentFormId(Long consentFormId);
}
