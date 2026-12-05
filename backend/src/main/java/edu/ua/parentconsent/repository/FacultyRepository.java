package edu.ua.parentconsent.repository;

import edu.ua.parentconsent.entity.Faculty;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FacultyRepository extends JpaRepository<Faculty, Long> {

    Optional<Faculty> findByUserId(Long userId);

    Optional<Faculty> findByEmployeeIdIgnoreCase(String employeeId);

    boolean existsByEmployeeIdIgnoreCase(String employeeId);

    List<Faculty> findAllByOrderByCreatedAtDesc();
}
