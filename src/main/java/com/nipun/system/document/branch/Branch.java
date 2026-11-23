package com.nipun.system.document.branch;

import com.nipun.system.document.Status;
import com.nipun.system.document.base.Document;
import com.nipun.system.document.content.Content;
import com.nipun.system.document.version.Version;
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
@Table(name = "document_branches")
public class Branch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "public_id")
    private UUID publicId;

    @Column(name = "branch_name")
    private String branchName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id")
    private Document document;

    @OneToOne(
            cascade = {
                    CascadeType.PERSIST,
                    CascadeType.MERGE,
                    CascadeType.REMOVE
            },
            orphanRemoval = true,
            fetch = FetchType.LAZY
    )
    @JoinColumn(name = "content_id")
    private Content content;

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
            mappedBy = "branch",
            cascade = {CascadeType.REMOVE},
            orphanRemoval = true,
            fetch = FetchType.LAZY
    )
    private Set<Version> versions = new HashSet<>();

    @Column(name = "trashed_at")
    private LocalDateTime trashedAt;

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

    public String getBranchContent() {
        return this.content.getContent();
    }

    public void setBranchContent(String content) {
        this.content.setContent(content);
    }

    /**
     * Replaces the branch content and bumps {@code updatedAt} on the branch and its document.
     * Content is a separate entity, so both parents are dirtied explicitly for recency sorting.
     */
    public void replaceContent(String content) {
        setBranchContent(content);
        var now = LocalDateTime.now();
        this.updatedAt = now;
        this.document.setUpdatedAt(now);
    }
}
