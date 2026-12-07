package edu.ua.parentconsent.repository;

import edu.ua.parentconsent.entity.ElectronicSignature;
import edu.ua.parentconsent.entity.enums.SignerRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ElectronicSignatureRepository extends JpaRepository<ElectronicSignature, Long> {

    List<ElectronicSignature> findAllBySignerUserIdOrderBySignedAtDesc(Long signerUserId);

    List<ElectronicSignature> findAllBySignerRoleOrderBySignedAtDesc(SignerRole signerRole);
}
