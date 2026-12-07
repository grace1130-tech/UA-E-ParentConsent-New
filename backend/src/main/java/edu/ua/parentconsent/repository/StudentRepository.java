package edu.ua.parentconsent.repository;

import edu.ua.parentconsent.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StudentRepository extends JpaRepository<Student, Long> {

    Optional<Student> findByStudentNumberIgnoreCase(String studentNumber);

    Optional<Student> findByOfficialEmailIgnoreCase(String officialEmail);

    Optional<Student> findByUserId(Long userId);

    boolean existsByStudentNumberIgnoreCase(String studentNumber);

    List<Student> findAllBySectionIdOrderByLastNameAscFirstNameAsc(Long sectionId);

    List<Student> findAllBySectionIdInAndAuthorizedRecordTrueOrderByLastNameAscFirstNameAsc(Collection<Long> sectionIds);

    List<Student> findAllByIdInAndAuthorizedRecordTrue(Collection<Long> ids);

    List<Student> findAllByAuthorizedRecordTrueOrderByLastNameAscFirstNameAsc();
}
