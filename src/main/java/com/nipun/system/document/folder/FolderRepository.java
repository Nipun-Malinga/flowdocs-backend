package com.nipun.system.document.folder;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FolderRepository extends JpaRepository<Folder, Long> {
    Optional<Folder> findByPublicIdAndOwnerId(UUID folderId, Long ownerId);

    @EntityGraph(attributePaths = "parentFolder")
    List<Folder> findAllByOwnerIdOrderByNameAscIdAsc(Long ownerId);
}
