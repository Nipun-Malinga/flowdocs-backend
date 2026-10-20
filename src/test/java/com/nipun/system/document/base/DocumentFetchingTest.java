package com.nipun.system.document.base;

import com.nipun.system.document.Status;
import com.nipun.system.document.base.dtos.DocumentFilter;
import com.nipun.system.document.base.specification.DocumentSpecification;
import com.nipun.system.document.branch.Branch;
import com.nipun.system.document.folder.Folder;
import com.nipun.system.document.share.Permission;
import com.nipun.system.document.share.SharedDocument;
import com.nipun.system.document.trash.TrashService;
import com.nipun.system.document.trash.dtos.TrashedDocumentFilter;
import com.nipun.system.document.trash.specification.TrashedDocumentSpecification;
import com.nipun.system.user.User;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(showSql = false, properties = {
        "spring.flyway.enabled=false",
        "spring.docker.compose.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "spring.jpa.properties.hibernate.query.fail_on_pagination_over_collection_fetch=true",
        "logging.level.org.hibernate.stat=OFF",
        "logging.level.org.hibernate.engine.internal.StatisticalLoggingSessionEventListener=OFF"
})
@ContextConfiguration(classes = DocumentFetchingTest.Config.class)
class DocumentFetchingTest {
    @Configuration
    @EntityScan("com.nipun.system")
    @EnableJpaRepositories(basePackageClasses = DocumentRepository.class)
    static class Config {
    }

    @Autowired
    private DocumentRepository repository;
    @Autowired
    private EntityManager entityManager;

    private final DocumentMapper mapper = new DocumentMapperImpl();
    private Long ownerId;
    private final List<UUID> mainBranchIds = new ArrayList<>();

    @BeforeEach
    void seed() {
        var owner = new User();
        owner.setUsername("owner");
        entityManager.persist(owner);
        ownerId = owner.getId();
        var recipient = new User();
        recipient.setUsername("recipient");
        entityManager.persist(recipient);
        for (boolean trashed : List.of(false, true)) {
            for (int i = 0; i < 25; i++) {
                var document = new Document();
                document.setPublicId(UUID.randomUUID());
                document.setTitle("Document %02d".formatted(i));
                document.setOwner(owner);
                document.setStatus(Status.PRIVATE);
                document.setTrashed(trashed);
                entityManager.persist(document);
                var main = addBranch(document, "main", false);
                if (trashed) mainBranchIds.add(main.getPublicId());
                addBranch(document, "archived", true);
                if (i % 2 == 0) {
                    var share = new SharedDocument();
                    share.setDocument(document);
                    share.setSharedUser(recipient);
                    share.setPermission(Permission.READ_ONLY);
                    entityManager.persist(share);
                }
            }
        }
        // A matching title belonging to another user must never enter the owner's page.
        var foreign = new Document();
        foreign.setPublicId(UUID.randomUUID());
        foreign.setTitle("Document 00");
        foreign.setOwner(recipient);
        foreign.setStatus(Status.PRIVATE);
        foreign.setTrashed(true);
        entityManager.persist(foreign);
        addBranch(foreign, "main", false);
        entityManager.flush();
        entityManager.clear();
        statistics().clear();
    }

    @ParameterizedTest
    @CsvSource({"true,5", "true,20", "false,5", "false,20"})
    void fetchesOnlyTheRequestedPageWithConstantQueryCount(boolean trashed, int size) {
        var specification = trashed
                ? new TrashedDocumentSpecification().buildSpecification(ownerId,
                        new TrashedDocumentFilter(null, null))
                : new DocumentSpecification().buildSpecification(ownerId,
                        new DocumentFilter(null, null, null));
        var page = repository.findAllWithDetails(specification,
                PageRequest.of(0, size, Sort.by("title")));
        var responses = page.map(mapper::toDto);

        assertThat(responses.getTotalElements()).isEqualTo(25);
        assertThat(responses.getTotalPages()).isEqualTo((25 + size - 1) / size);
        assertThat(responses.getContent()).hasSize(size);
        for (int i = 0; i < size; i++) {
            var response = responses.getContent().get(i);
            assertThat(response.getTitle()).isEqualTo("Document %02d".formatted(i));
            assertThat(response.getOwnerId()).isEqualTo(ownerId);
            assertThat(response.isTrashed()).isEqualTo(trashed);
            assertThat(response.isShared()).isEqualTo(i % 2 == 0);
            assertThat(response.getBranchCount()).isEqualTo(trashed ? 0 : 1);
            assertThat(response.getMainBranchId()).isNotNull();
            if (trashed) assertThat(response.getMainBranchId()).isEqualTo(mainBranchIds.get(i));
        }
        // Documents + count + sharing + branches, with no extra queries from DTO mapping.
        assertThat(statistics().getPrepareStatementCount()).isEqualTo(4);
        assertThat(statistics().getEntityLoadCount()).isLessThan(25 * 3);
    }

    @ParameterizedTest
    @CsvSource({"true", "false"})
    void serviceMappingDoesNotIssuePerDocumentQueries(boolean trashed) {
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(ownerId, null, List.of()));
        SecurityContextHolder.setContext(context);
        try {
            var pageable = PageRequest.of(0, 20, Sort.by("title"));
            if (trashed) {
                var service = new TrashService(repository, null, mapper, null,
                        new TrashedDocumentSpecification(), null);
                var response = service.getAllTrashedDocuments(new TrashedDocumentFilter(null, null), pageable);
                assertThat(response.getTotalElements()).isEqualTo(25);
                assertThat(response.getContent()).hasSize(20);
                assertThat(response.getContent()).allSatisfy(trash -> {
                    assertThat(trash.getDocument().isTrashed()).isTrue();
                    assertThat(trash.getDocument().getMainBranchId()).isNotNull();
                });
            } else {
                var service = new DocumentService(repository, null, mapper, new DocumentSpecification(), null);
                var response = service.getAllDocuments(new DocumentFilter(null, null, null), pageable);
                assertThat(response.getTotalElements()).isEqualTo(25);
                assertThat(response.getContent()).hasSize(20);
                assertThat(response.getContent()).allSatisfy(document -> {
                    assertThat(document.isTrashed()).isFalse();
                    assertThat(document.getBranchCount()).isEqualTo(1);
                });
            }
            assertThat(statistics().getPrepareStatementCount()).isEqualTo(4);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void preservesFiltersAndOffsetAndSkipsFetchesForEmptyPages() {
        var specification = new TrashedDocumentSpecification().buildSpecification(ownerId,
                new TrashedDocumentFilter("Document 04", Status.PRIVATE));
        var page = repository.findAllWithDetails(specification, PageRequest.of(0, 5));
        assertThat(page.map(mapper::toDto).getContent()).singleElement().satisfies(response -> {
            assertThat(response.getTitle()).isEqualTo("Document 04");
            assertThat(response.isShared()).isTrue();
        });
        assertThat(page.getTotalElements()).isEqualTo(1);

        entityManager.clear();
        statistics().clear();
        var empty = repository.findAllWithDetails(specification, PageRequest.of(1, 5));
        assertThat(empty.getContent()).isEmpty();
        assertThat(empty.getTotalElements()).isEqualTo(1);
        assertThat(statistics().getPrepareStatementCount()).isEqualTo(2);
        assertThat(statistics().getEntityLoadCount()).isZero();
    }

    @Test
    void preservesOrderOnSubsequentPages() {
        var specification = new TrashedDocumentSpecification().buildSpecification(ownerId,
                new TrashedDocumentFilter(null, null));
        var page = repository.findAllWithDetails(specification,
                PageRequest.of(1, 5, Sort.by(Sort.Direction.DESC, "title")));
        assertThat(page.map(mapper::toDto).getContent()).extracting("title")
                .containsExactly("Document 19", "Document 18", "Document 17", "Document 16", "Document 15");
        assertThat(page.getTotalElements()).isEqualTo(25);
        assertThat(statistics().getPrepareStatementCount()).isEqualTo(4);
    }

    @Test
    void doesNotLoadFoldersOrTheirAncestorsDuringTrashMapping() {
        var documents = entityManager.createQuery(
                        "select d from Document d where d.trashed = true and d.owner.id = :ownerId",
                        Document.class)
                .setParameter("ownerId", ownerId)
                .getResultList();
        insertFolder(100_000L, null);
        for (int i = 0; i < documents.size(); i++) {
            long folderId = 100_001L + i;
            insertFolder(folderId, 100_000L);
            documents.get(i).setFolder(entityManager.getReference(Folder.class, folderId));
        }
        entityManager.flush();
        entityManager.clear();
        statistics().clear();

        var specification = new TrashedDocumentSpecification().buildSpecification(ownerId,
                new TrashedDocumentFilter(null, null));
        var responses = repository.findAllWithDetails(specification,
                PageRequest.of(0, 20, Sort.by("title"))).map(mapper::toDto);

        assertThat(responses.getContent()).hasSize(20);
        assertThat(responses.getTotalElements()).isEqualTo(25);
        assertThat(statistics().getPrepareStatementCount()).isEqualTo(4);
        assertThat(statistics().getEntityStatistics(Folder.class.getName()).getLoadCount()).isZero();
    }

    @Test
    void fetchesCompleteCollectionsForDocumentsWithMultipleSharedUsersAndBranches() {
        var document = entityManager.createQuery(
                        "select d from Document d where d.trashed = true and d.owner.id = :ownerId and d.title = :title",
                        Document.class)
                .setParameter("ownerId", ownerId)
                .setParameter("title", "Document 00")
                .getSingleResult();
        var recipient = new User();
        recipient.setUsername("second-recipient");
        entityManager.persist(recipient);
        var share = new SharedDocument();
        share.setDocument(document);
        share.setSharedUser(recipient);
        share.setPermission(Permission.READ_ONLY);
        entityManager.persist(share);
        entityManager.flush();
        entityManager.clear();
        statistics().clear();

        var specification = new TrashedDocumentSpecification().buildSpecification(ownerId,
                new TrashedDocumentFilter(null, null));
        var page = repository.findAllWithDetails(specification,
                PageRequest.of(0, 5, Sort.by("title")));

        assertThat(page.getContent()).hasSize(5);
        assertThat(page.getTotalElements()).isEqualTo(25);
        assertThat(page.getContent().getFirst().getSharedDocuments()).hasSize(2);
        assertThat(page.getContent().getFirst().getBranches()).hasSize(2);
        assertThat(page.map(mapper::toDto).getContent().getFirst().getMainBranchId())
                .isEqualTo(mainBranchIds.getFirst());
        assertThat(statistics().getPrepareStatementCount()).isEqualTo(4);
    }

    private void insertFolder(Long id, Long parentId) {
        // Supply the database-managed timestamp explicitly in the generated H2 schema.
        entityManager.createNativeQuery("""
                        insert into folders (id, public_id, name, created_at, owner_id, parent_folder)
                        values (:id, :publicId, :name, current_timestamp, :ownerId, :parentId)
                        """)
                .setParameter("id", id)
                .setParameter("publicId", UUID.randomUUID())
                .setParameter("name", "Folder " + id)
                .setParameter("ownerId", ownerId)
                .setParameter("parentId", parentId)
                .executeUpdate();
    }

    private Branch addBranch(Document document, String name, boolean trashed) {
        var branch = new Branch();
        branch.setPublicId(UUID.randomUUID());
        branch.setBranchName(name);
        branch.setDocument(document);
        branch.setOwner(document.getOwner());
        branch.setTrashed(trashed);
        entityManager.persist(branch);
        return branch;
    }

    private org.hibernate.stat.Statistics statistics() {
        return entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
    }
}
