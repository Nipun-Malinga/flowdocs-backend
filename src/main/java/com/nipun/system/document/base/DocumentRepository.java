package com.nipun.system.document.base;

import org.jspecify.annotations.NonNull;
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

public interface DocumentRepository extends JpaRepository<Document, Long>, JpaSpecificationExecutor<Document> {
    @EntityGraph(attributePaths = {"owner", "sharedDocuments"})
    @Query("select d from Document d where d.owner.id = :ownerId and d.trashedAt is null")
    Page<Document> findAllByOwnerId(@Param("ownerId") Long ownerId, Pageable pageable);

    @EntityGraph(attributePaths = {"owner", "sharedDocuments"})
    Optional<Document> findByPublicIdAndOwnerId(UUID publicId, Long ownerId);

    @EntityGraph(attributePaths = {"sharedDocuments"})
    @Query("select d from Document d join SharedDocument s on d.id = s.document.id where s.sharedUser.id = :userId and d.trashedAt is null")
    Page<Document> findAllSharedDocumentsWithUser(@Param("userId") Long userId, Pageable pageable);

    @EntityGraph(attributePaths = {"sharedDocuments"})
    Optional<Document> findByPublicId(UUID publicId);

    int countAllByOwnerIdAndTrashedAtIsNull(Long ownerId);

    @Query("select count(d) from Document d where d.owner.id = :userId and d.trashedAt is null and d.favorite = true")
    int countAllFavoriteDocumentByUser(@Param("userId") Long userId);

    int countAllByTrashedAtIsNotNullAndOwnerId(Long ownerId);

    @NonNull
    @Override
    @EntityGraph(attributePaths = {"owner", "sharedDocuments", "branches"})
    Page<Document> findAll(Specification<Document> spec, @NonNull Pageable pageable);
}
