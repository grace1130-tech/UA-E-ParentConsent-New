package edu.ua.parentconsent.repository;

import edu.ua.parentconsent.entity.User;
import edu.ua.parentconsent.entity.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<User> findAllByRoleOrderByCreatedAtDesc(UserRole role);

    long countByRole(UserRole role);
}
