package com.nipun.system.document.share;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface SharedDocumentRepository extends JpaRepository<SharedDocument, Long>, JpaSpecificationExecutor<SharedDocument> {
    @Override
    @EntityGraph(attributePaths = "sharedUser")
    Page<SharedDocument> findAll(Specification<SharedDocument> specification, Pageable pageable);

    Optional<SharedDocument> findByDocumentIdAndSharedUserId(Long documentId, Long userId);

    Optional<SharedDocument> findByDocumentPublicIdAndSharedUserId(UUID documentId, Long userId);

    @Query("select count(s) from SharedDocument s where s.sharedUser.id = :userId and s.document.trashedAt is null")
    int countAllBySharedUserId(@Param("userId") Long userId);
}
