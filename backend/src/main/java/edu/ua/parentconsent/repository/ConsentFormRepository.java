package edu.ua.parentconsent.repository;

import edu.ua.parentconsent.entity.ConsentForm;
import edu.ua.parentconsent.entity.enums.ConsentFormStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ConsentFormRepository extends JpaRepository<ConsentForm, Long> {

    Optional<ConsentForm> findByControlNumber(String controlNumber);

    List<ConsentForm> findAllByCreatedByFacultyIdOrderByCreatedAtDesc(Long facultyId);

    List<ConsentForm> findAllByCreatedByFacultyIdAndStatusOrderByCreatedAtDesc(Long facultyId, ConsentFormStatus status);

    List<ConsentForm> findAllByStatusOrderByCreatedAtDesc(ConsentFormStatus status);

    List<ConsentForm> findAllByStatusInOrderByCreatedAtDesc(Collection<ConsentFormStatus> statuses);

    List<ConsentForm> findAllByOrderByCreatedAtDesc();

    long countByStatus(ConsentFormStatus status);
}
