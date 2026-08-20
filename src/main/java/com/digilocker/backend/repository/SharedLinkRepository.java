package com.digilocker.backend.repository;

import com.digilocker.backend.entity.SharedLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SharedLinkRepository extends JpaRepository<SharedLink, Long> {
    Optional<SharedLink> findByToken(String token);
    List<SharedLink> findBySharedById(Long userId);
    List<SharedLink> findByDocumentId(Long documentId);
}
