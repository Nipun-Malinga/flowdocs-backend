package com.nipun.system.document.folder;

import com.nipun.system.document.base.Document;
import com.nipun.system.document.base.exceptions.DocumentNotFoundException;
import com.nipun.system.user.User;
import jakarta.persistence.*;
import lombok.*;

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
@Table(name = "folders")
public class Folder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "public_id")
    private UUID publicId;

    @ManyToOne
    @JoinColumn(name = "parent_folder")
    private Folder parentFolder;

    // Reparenting must not delete the folder as an orphan of its previous parent.
    @Builder.Default
    @OneToMany(mappedBy = "parentFolder", cascade = {CascadeType.PERSIST, CascadeType.MERGE, CascadeType.REMOVE})
    private Set<Folder> subFolders = new HashSet<>();

    @Builder.Default
    @OneToMany(mappedBy = "folder", cascade = CascadeType.REMOVE)
    private Set<Document> documents = new HashSet<>();

    @Column(nullable = false)
    private String name;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @ManyToOne
    @JoinColumn(name = "owner_id")
    private User owner;

    @PrePersist
    public void setCreatedAt() {
        publicId = UUID.randomUUID();
        createdAt = LocalDateTime.now();
    }

    public void addSubFolder(Folder folder) {
        folder.moveTo(this);
    }

    public void removeSubFolder(Folder folder) {
        if (subFolders.remove(folder)) {
            folder.setParentFolder(null);
        }
    }

    public void moveTo(Folder parent) {
        for (var ancestor = parent; ancestor != null; ancestor = ancestor.getParentFolder()) {
            if (isSameFolder(ancestor)) {
                throw new IllegalArgumentException("A folder cannot be moved into itself or one of its descendants");
            }
        }

        removeFromParent();
        parentFolder = parent;
        if (parent != null) {
            parent.getSubFolders().add(this);
        }
    }

    public void removeFromParent() {
        if (parentFolder != null) {
            parentFolder.getSubFolders().remove(this);
            parentFolder = null;
        }
    }

    public void addDocument(Document document) {
        if (document.getFolder() != null) {
            document.getFolder().getDocuments().remove(document);
        }
        document.setFolder(this);
        documents.add(document);
    }

    public void removeDocument(Document document) {
        requireDocument(document);
        documents.remove(document);
        document.setFolder(null);
    }

    public void moveDocument(Document document, Folder target) {
        requireDocument(document);
        target.addDocument(document);
    }

    private void requireDocument(Document document) {
        if (!isSameFolder(document.getFolder())) {
            throw new DocumentNotFoundException();
        }
    }

    private boolean isSameFolder(Folder folder) {
        return folder != null && (folder == this || publicId != null && publicId.equals(folder.getPublicId()));
    }
}
