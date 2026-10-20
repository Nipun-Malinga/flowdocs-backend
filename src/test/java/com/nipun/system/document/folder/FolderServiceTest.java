package com.nipun.system.document.folder;

import com.nipun.system.document.Status;
import com.nipun.system.document.base.Document;
import com.nipun.system.document.base.DocumentMapperImpl;
import com.nipun.system.document.base.exceptions.DocumentNotFoundException;
import com.nipun.system.document.base.specification.DocumentSpecification;
import com.nipun.system.document.branch.Branch;
import com.nipun.system.document.content.Content;
import com.nipun.system.document.folder.dtos.FolderRequest;
import com.nipun.system.document.folder.exceptions.FolderNotFoundException;
import com.nipun.system.document.share.Permission;
import com.nipun.system.document.share.SharedDocument;
import com.nipun.system.document.version.Version;
import com.nipun.system.user.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.jdbc.Sql;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest(showSql = false, properties = {
        "spring.flyway.enabled=false",
        "spring.docker.compose.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@ContextConfiguration(classes = FolderServiceTest.Config.class)
// Match the database-generated timestamp defined by Flyway V2.
@Sql(statements = "ALTER TABLE folders ALTER COLUMN created_at SET DEFAULT CURRENT_TIMESTAMP")
class FolderServiceTest {
    @Configuration
    @EntityScan("com.nipun.system")
    @EnableJpaRepositories("com.nipun.system")
    @Import({FolderService.class, FolderMapperImpl.class, DocumentMapperImpl.class, DocumentSpecification.class})
    static class Config {
    }

    @Autowired
    private FolderService service;
    @Autowired
    private EntityManager em;

    private User owner;
    private User other;
    private long sequence;

    @BeforeEach
    void authenticateOwner() {
        owner = user("owner");
        other = user("other");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(owner.getId(), null, List.of()));
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listsOnlyOwnedFoldersAtEveryDepthAndReflectsMoves() {
        assertThat(service.getFolders()).isEmpty();
        var root = service.createFolder(new FolderRequest("Projects"));
        var child = service.createSubFolder(root.getId(), new FolderRequest("Planning"));
        folder(other, null);
        flushAndClear();
        var folders = service.getFolders();
        assertThat(folders).extracting("id").containsExactly(child.getId(), root.getId());
        assertThat(folders.get(0).getParentFolderId()).isEqualTo(root.getId());
        service.moveFolder(child.getId(), null);
        flushAndClear();
        assertThat(service.getFolders()).allMatch(folder -> folder.getParentFolderId() == null);
    }

    @Test
    void createsRootAndNestedFoldersOwnedByAuthenticatedUser() {
        var root = service.createFolder(new FolderRequest("Projects"));
        var child = service.createSubFolder(root.getId(), new FolderRequest("Notes"));
        flushAndClear();

        assertThat(root.getParentFolderId()).isNull();
        assertThat(child.getParentFolderId()).isEqualTo(root.getId());
        assertThat(findFolder(child.getId()).getOwner().getId()).isEqualTo(owner.getId());
    }

    @Test
    void removesDocumentFromFolderWithoutDeletingItsContent() {
        var folder = folder(owner, null);
        var document = document(folder);
        flushAndClear();

        service.removeDocumentFromFolder(folder.getPublicId(), document.getPublicId());
        flushAndClear();

        var saved = em.find(Document.class, document.getId());
        assertThat(saved.getFolder()).isNull();
        assertThat(saved.getBranches()).singleElement().satisfies(branch ->
                assertThat(branch.getBranchContent()).isEqualTo("Document body"));
        assertThat(em.find(Folder.class, folder.getId())).isNotNull();
    }

    @Test
    void movesDocumentWithoutDeletingContentWhenSourceFolderIsDeleted() {
        var source = folder(owner, null);
        var target = folder(owner, null);
        var document = document(source);
        flushAndClear();

        service.moveDocument(source.getPublicId(), document.getPublicId(), target.getPublicId());
        service.removeFolder(source.getPublicId());
        flushAndClear();

        var saved = em.find(Document.class, document.getId());
        assertThat(saved.getFolder().getId()).isEqualTo(target.getId());
        assertThat(saved.getBranches()).hasSize(1);
    }

    @Test
    void rejectsDocumentRemovalAndMoveWhenDocumentIsNotInSourceFolder() {
        var source = folder(owner, null);
        var actual = folder(owner, null);
        var document = document(actual);
        flushAndClear();

        assertThatThrownBy(() -> service.removeDocumentFromFolder(source.getPublicId(), document.getPublicId()))
                .isInstanceOf(DocumentNotFoundException.class);
        assertThatThrownBy(() -> service.moveDocument(source.getPublicId(), document.getPublicId(), actual.getPublicId()))
                .isInstanceOf(DocumentNotFoundException.class);
        assertThat(em.find(Document.class, document.getId()).getFolder().getId()).isEqualTo(actual.getId());
    }

    @Test
    void rejectsMovingDocumentToAnotherUsersFolderWithoutChangingSource() {
        var source = folder(owner, null);
        var target = folder(other, null);
        var document = document(source);
        flushAndClear();

        assertThatThrownBy(() -> service.moveDocument(source.getPublicId(), document.getPublicId(), target.getPublicId()))
                .isInstanceOf(FolderNotFoundException.class);
        assertThat(em.find(Document.class, document.getId()).getFolder().getId()).isEqualTo(source.getId());
    }

    @Test
    void movesFolderAndAllDescendantsWithoutDeletingThemOnFlush() {
        var source = folder(owner, null);
        var target = folder(owner, null);
        var moving = folder(owner, source);
        var child = folder(owner, moving);
        var directDocument = document(moving);
        var nestedDocument = document(child);
        flushAndClear();

        var result = service.moveFolder(moving.getPublicId(), target.getPublicId());
        service.removeFolder(source.getPublicId());
        flushAndClear();

        assertThat(result.getParentFolderId()).isEqualTo(target.getPublicId());
        assertThat(em.find(Folder.class, moving.getId()).getParentFolder().getId()).isEqualTo(target.getId());
        assertThat(em.find(Folder.class, child.getId()).getParentFolder().getId()).isEqualTo(moving.getId());
        assertThat(em.find(Document.class, directDocument.getId()).getFolder().getId()).isEqualTo(moving.getId());
        assertThat(em.find(Document.class, nestedDocument.getId()).getBranches()).hasSize(1);
    }

    @Test
    void movesFolderToRootAndAllowsMovingToItsCurrentParent() {
        var parent = folder(owner, null);
        var child = folder(owner, parent);
        flushAndClear();

        service.moveFolder(child.getPublicId(), parent.getPublicId());
        flushAndClear();
        assertThat(em.find(Folder.class, child.getId()).getParentFolder().getId()).isEqualTo(parent.getId());

        var result = service.moveFolder(child.getPublicId(), null);
        flushAndClear();
        assertThat(result.getParentFolderId()).isNull();
        assertThat(em.find(Folder.class, child.getId()).getParentFolder()).isNull();
        assertThat(em.find(Folder.class, parent.getId()).getSubFolders()).isEmpty();
    }

    @Test
    void rejectsMovingFolderIntoItselfOrItsDescendant() {
        var root = folder(owner, null);
        var child = folder(owner, root);
        var grandchild = folder(owner, child);
        flushAndClear();

        for (var target : List.of(root, child, grandchild)) {
            assertThatThrownBy(() -> service.moveFolder(root.getPublicId(), target.getPublicId()))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        assertThat(em.find(Folder.class, root.getId()).getParentFolder()).isNull();
    }

    @Test
    void rejectsMutationsOfAnotherUsersFolderAndForeignDestination() {
        var own = folder(owner, null);
        var foreign = folder(other, null);
        var foreignDocument = document(foreign);
        flushAndClear();

        assertThatThrownBy(() -> service.removeFolder(foreign.getPublicId())).isInstanceOf(FolderNotFoundException.class);
        assertThatThrownBy(() -> service.moveFolder(foreign.getPublicId(), own.getPublicId()))
                .isInstanceOf(FolderNotFoundException.class);
        assertThatThrownBy(() -> service.moveFolder(own.getPublicId(), foreign.getPublicId()))
                .isInstanceOf(FolderNotFoundException.class);
        assertThatThrownBy(() -> service.createSubFolder(foreign.getPublicId(), new FolderRequest("Hidden")))
                .isInstanceOf(FolderNotFoundException.class);
        assertThatThrownBy(() -> service.removeDocumentFromFolder(foreign.getPublicId(), foreignDocument.getPublicId()))
                .isInstanceOf(FolderNotFoundException.class);
        assertThatThrownBy(() -> service.addDocumentToFolder(own.getPublicId(), foreignDocument.getPublicId()))
                .isInstanceOf(DocumentNotFoundException.class);
        assertThat(em.find(Folder.class, foreign.getId())).isNotNull();
        assertThat(em.find(Document.class, foreignDocument.getId())).isNotNull();
    }

    @Test
    void removesSubtreeIncludingDocumentsBranchesVersionsAndContentButPreservesSiblings() {
        var parent = folder(owner, null);
        var removing = folder(owner, parent);
        var child = folder(owner, removing);
        var sibling = folder(owner, parent);
        var keep = document(sibling);
        var direct = document(removing);
        var nested = document(child);
        var branch = nested.getBranches().iterator().next();
        var version = new Version();
        version.setPublicId(uuid());
        version.setBranch(branch);
        version.setContent(new Content(null, "Snapshot"));
        version.setCreatedBy(owner);
        version.setVersionTitle("First version");
        em.persist(version);
        branch.getVersions().add(version);
        var share = new SharedDocument();
        share.setDocument(nested);
        share.setSharedUser(other);
        share.setPermission(Permission.READ_ONLY);
        em.persist(share);
        nested.getSharedDocuments().add(share);
        var branchId = branch.getId();
        var contentId = branch.getContent().getId();
        var versionContentId = version.getContent().getId();
        flushAndClear();

        service.removeFolder(removing.getPublicId());
        flushAndClear();

        assertThat(em.find(Folder.class, removing.getId())).isNull();
        assertThat(em.find(Folder.class, child.getId())).isNull();
        assertThat(em.find(Document.class, direct.getId())).isNull();
        assertThat(em.find(Document.class, nested.getId())).isNull();
        assertThat(em.find(Branch.class, branchId)).isNull();
        assertThat(em.find(Content.class, contentId)).isNull();
        assertThat(em.find(Version.class, version.getId())).isNull();
        assertThat(em.find(Content.class, versionContentId)).isNull();
        assertThat(em.find(SharedDocument.class, share.getId())).isNull();
        assertThat(em.find(Document.class, keep.getId())).isNotNull();
        assertThat(em.find(Folder.class, parent.getId()).getSubFolders()).extracting(Folder::getId)
                .containsExactly(sibling.getId());
    }

    private User user(String username) {
        var user = new User();
        user.setUsername(username);
        em.persist(user);
        return user;
    }

    private Folder folder(User user, Folder parent) {
        var folder = new Folder();
        folder.setPublicId(uuid());
        folder.setName("Folder " + sequence);
        folder.setOwner(user);
        if (parent != null) parent.addSubFolder(folder);
        em.persist(folder);
        return folder;
    }

    private Document document(Folder folder) {
        var document = new Document();
        document.setPublicId(uuid());
        document.setTitle("Document");
        document.setOwner(folder.getOwner());
        document.setStatus(Status.PRIVATE);
        document.setFolder(folder);
        var branch = new Branch();
        branch.setPublicId(uuid());
        branch.setBranchName("main");
        branch.setOwner(folder.getOwner());
        branch.setDocument(document);
        branch.setContent(new Content(null, "Document body"));
        document.addBranch(branch);
        em.persist(document);
        return document;
    }

    private Folder findFolder(UUID publicId) {
        return em.createQuery("select f from Folder f where f.publicId = :id", Folder.class)
                .setParameter("id", publicId).getSingleResult();
    }

    private UUID uuid() {
        return new UUID(0, ++sequence);
    }

    private void flushAndClear() {
        em.flush();
        em.clear();
    }
}
