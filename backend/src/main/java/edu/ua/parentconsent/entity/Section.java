package edu.ua.parentconsent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Academic class section used to organize students and assign consent slips.
 */
@Entity
@Table(
        name = "sections",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_section_identity",
                        columnNames = {"department_college", "year_level", "section_name", "academic_year"}
                )
        },
        indexes = {
                @Index(name = "idx_sections_department", columnList = "department_college")
        }
)
public class Section extends BaseTimestampedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "department_college", nullable = false, length = 120)
    private String departmentCollege;

    @Column(name = "program", nullable = false, length = 120)
    private String program;

    @Column(name = "year_level", nullable = false, length = 30)
    private String yearLevel;

    @Column(name = "section_name", nullable = false, length = 50)
    private String sectionName;

    @Column(name = "academic_year", nullable = false, length = 20)
    private String academicYear;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    protected Section() {
    }

    public Section(String departmentCollege, String program, String yearLevel, String sectionName, String academicYear) {
        this.departmentCollege = departmentCollege;
        this.program = program;
        this.yearLevel = yearLevel;
        this.sectionName = sectionName;
        this.academicYear = academicYear;
    }

    public Long getId() {
        return id;
    }

    public String getDepartmentCollege() {
        return departmentCollege;
    }

    public void setDepartmentCollege(String departmentCollege) {
        this.departmentCollege = departmentCollege;
    }

    public String getProgram() {
        return program;
    }

    public void setProgram(String program) {
        this.program = program;
    }

    public String getYearLevel() {
        return yearLevel;
    }

    public void setYearLevel(String yearLevel) {
        this.yearLevel = yearLevel;
    }

    public String getSectionName() {
        return sectionName;
    }

    public void setSectionName(String sectionName) {
        this.sectionName = sectionName;
    }

    public String getAcademicYear() {
        return academicYear;
    }

    public void setAcademicYear(String academicYear) {
        this.academicYear = academicYear;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
