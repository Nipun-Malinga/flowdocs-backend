package com.nipun.system.document.share;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface SharedDocumentRepository extends JpaRepository<SharedDocument, Long> {
    Optional<SharedDocument> findByDocumentIdAndSharedUserId(Long documentId, Long userId);

    Optional<SharedDocument> findByDocumentPublicIdAndSharedUserId(UUID documentId, Long userId);

    @Query("select count(s) from SharedDocument s where s.sharedUser.id = :userId and s.document.trashed = false")
    int countAllBySharedUserId(@Param("userId") Long userId);
}
