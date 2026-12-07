package edu.ua.parentconsent.repository;

import edu.ua.parentconsent.entity.EmailVerification;
import edu.ua.parentconsent.entity.enums.VerificationPurpose;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EmailVerificationRepository extends JpaRepository<EmailVerification, Long> {

    Optional<EmailVerification> findTopByEmailIgnoreCaseAndPurposeAndInvalidatedFalseAndUsedFalseOrderByCreatedAtDesc(
            String email,
            VerificationPurpose purpose
    );

    Optional<EmailVerification> findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(
            String email,
            VerificationPurpose purpose
    );

    @Modifying
    @Query("""
            UPDATE EmailVerification ev
               SET ev.invalidated = true
             WHERE LOWER(ev.email) = LOWER(:email)
               AND ev.purpose = :purpose
               AND ev.invalidated = false
               AND ev.used = false
            """)
    int invalidateActiveOtps(@Param("email") String email, @Param("purpose") VerificationPurpose purpose);
}
