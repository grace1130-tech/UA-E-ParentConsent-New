package edu.ua.parentconsent.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * Faculty / Adviser profile created by the Director or authorized IT personnel.
 */
@Entity
@Table(
        name = "faculty",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_faculty_user", columnNames = "user_id"),
                @UniqueConstraint(name = "uk_faculty_employee_id", columnNames = "employee_id")
        },
        indexes = {
                @Index(name = "idx_faculty_department", columnList = "department_college")
        }
)
public class Faculty extends BaseTimestampedEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_faculty_user"))
    private User user;

    @Column(name = "employee_id", nullable = false, length = 40)
    private String employeeId;

    @Column(name = "department_college", nullable = false, length = 120)
    private String departmentCollege;

    @Column(name = "designation", length = 100)
    private String designation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id", foreignKey = @ForeignKey(name = "fk_faculty_created_by"))
    private User createdByUser;

    protected Faculty() {
    }

    public Faculty(User user, String employeeId, String departmentCollege, String designation, User createdByUser) {
        this.user = user;
        this.employeeId = employeeId;
        this.departmentCollege = departmentCollege;
        this.designation = designation;
        this.createdByUser = createdByUser;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getEmployeeId() {
        return employeeId;
    }

    public void setEmployeeId(String employeeId) {
        this.employeeId = employeeId;
    }

    public String getDepartmentCollege() {
        return departmentCollege;
    }

    public void setDepartmentCollege(String departmentCollege) {
        this.departmentCollege = departmentCollege;
    }

    public String getDesignation() {
        return designation;
    }

    public void setDesignation(String designation) {
        this.designation = designation;
    }

    public User getCreatedByUser() {
        return createdByUser;
    }

    public void setCreatedByUser(User createdByUser) {
        this.createdByUser = createdByUser;
    }
}
