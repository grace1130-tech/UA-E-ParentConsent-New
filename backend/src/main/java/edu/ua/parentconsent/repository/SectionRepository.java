package edu.ua.parentconsent.repository;

import edu.ua.parentconsent.entity.Section;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SectionRepository extends JpaRepository<Section, Long> {

    List<Section> findAllByActiveTrueOrderByDepartmentCollegeAscYearLevelAscSectionNameAsc();

    Optional<Section> findByDepartmentCollegeAndYearLevelAndSectionNameAndAcademicYear(
            String departmentCollege,
            String yearLevel,
            String sectionName,
            String academicYear
    );
}
