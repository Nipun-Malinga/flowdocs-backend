package com.nipun.system.document.branch;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface BranchRepository extends JpaRepository<Branch, Long>, JpaSpecificationExecutor<Branch> {
    @EntityGraph(attributePaths = {"content"})
    Optional<Branch> findByPublicIdAndDocumentId(UUID branchId, Long documentId);

    @EntityGraph(attributePaths = {"content"})
    Optional<Branch> findByPublicIdAndDocumentPublicId(UUID branchId, UUID documentId);

    @EntityGraph(attributePaths = {"content", "document"})
    @Query("select b from Branch b where b.publicId = :branchId and b.document.publicId = :documentId "
            + "and b.trashedAt is null and b.document.trashedAt is null")
    Optional<Branch> findActiveByPublicIds(@Param("documentId") UUID documentId, @Param("branchId") UUID branchId);

    Boolean existsByBranchNameAndDocumentId(String branchName, Long documentId);

    @EntityGraph(attributePaths = {"document"})
    @Query("select b from Branch b where b.document.id = :documentId and b.trashedAt is null and b.document.trashedAt is null")
    Page<Branch> findAllByDocumentId(@Param("documentId") Long documentId, Pageable pageable);

    @Query("select count(b) from Branch b where b.document.id = :documentId and b.trashedAt is null and b.document.trashedAt is null")
    int countAllByDocumentId(@Param("documentId") Long documentId);

    Page<Branch> findAllByTrashedAtIsNotNullAndDocumentOwnerId(Long documentOwnerId, Pageable pageable);

    int countAllByTrashedAtIsNotNullAndDocumentOwnerId(Long documentOwnerId);
}
