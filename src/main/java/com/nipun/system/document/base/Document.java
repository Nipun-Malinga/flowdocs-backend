package com.nipun.system.document.base;

import com.nipun.system.document.Status;
import com.nipun.system.document.branch.Branch;
import com.nipun.system.document.branch.exceptions.CollaborativeDocumentException;
import com.nipun.system.document.folder.Folder;
import com.nipun.system.document.share.SharedDocument;
import com.nipun.system.user.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "documents")
public class Document {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "public_id")
    private UUID publicId;

    @Column(name = "title")
    private String title;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private User owner;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private Status status;

    @OneToMany(
            mappedBy = "document",
            cascade = {CascadeType.MERGE, CascadeType.REMOVE},
            orphanRemoval = true,
            fetch = FetchType.LAZY
    )
    private Set<SharedDocument> sharedDocuments = new HashSet<>();

    @Builder.Default
    @OneToMany(
            mappedBy = "document",
            cascade = {CascadeType.PERSIST, CascadeType.MERGE, CascadeType.REMOVE},
            orphanRemoval = true,
            fetch = FetchType.LAZY
    )
    private Set<Branch> branches = new HashSet<>();

    @Column(name = "trashed_at")
    private LocalDateTime trashedAt;

    @Column(name = "favorite")
    private boolean favorite;

    @ManyToOne
    @JoinColumn(name = "folder_id")
    private Folder folder;

    public boolean isTrashed() {
        return trashedAt != null;
    }

    public void trash() {
        if (!isTrashed()) {
            trashedAt = LocalDateTime.now();
        }
    }

    public void restore() {
        trashedAt = null;
    }

    public UUID getMainBranchId() {
        return branches.stream()
                .filter(b -> b.getBranchName().equals("main"))
                .findFirst()
                .orElseThrow()
                .getPublicId();
    }

    public boolean isSharedDocument() {
        return sharedDocuments != null && !sharedDocuments.isEmpty();
    }

    /** Shared documents are edited through the CRDT server; REST content writes would be overwritten. */
    public void assertNotCollaborative() {
        if (isSharedDocument())
            throw new CollaborativeDocumentException();
    }

    public void addSharedDocument(SharedDocument document) {
        sharedDocuments.add(document);
    }

    public Set<SharedDocument> getSharedUsers() {
        return getSharedDocuments();
    }

    public void removeSharedUser(Long userId) {
        getSharedDocuments().removeIf(shDoc -> shDoc.getSharedUser().getId().equals(userId));
    }

    public void addBranch(Branch branch) {
        branches.add(branch);
    }

    public int getActiveBranchCount() {
        if (isTrashed()) return 0;

        return (int) branches.stream()
                .filter(branch -> !branch.isTrashed())
                .count();
    }

    public Branch getBranch(UUID branchId) {
        return getBranches().stream()
                .filter(branch -> branch.getPublicId().equals(branchId))
                .findAny()
                .orElse(null);
    }

    public boolean getFavorite() {
        return favorite;
    }
}
