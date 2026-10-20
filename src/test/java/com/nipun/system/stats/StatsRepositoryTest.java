package com.nipun.system.stats;

import com.nipun.system.document.base.Document;
import com.nipun.system.document.branch.Branch;
import com.nipun.system.document.share.Permission;
import com.nipun.system.document.share.SharedDocument;
import com.nipun.system.user.User;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.test.context.ContextConfiguration;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(showSql = false, properties = {
        "spring.flyway.enabled=false",
        "spring.docker.compose.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
@ContextConfiguration(classes = StatsRepositoryTest.Config.class)
class StatsRepositoryTest {
    @Configuration
    @EntityScan("com.nipun.system")
    @EnableJpaRepositories(basePackageClasses = StatsRepository.class)
    static class Config {
    }

    @Autowired
    private StatsRepository repository;
    @Autowired
    private EntityManager entityManager;

    @Test
    void countsOnlyCurrentUserDataWithoutMultiplyingDocumentsBySharesOrBranches() {
        var owner = user("owner");
        var other = user("other");
        var recipient = user("recipient");
        var favorite = document(owner, true, false);
        document(owner, false, false);
        var trashed = document(owner, true, true);
        var incoming = document(other, true, false);
        var hiddenIncoming = document(other, false, true);
        document(other, false, false);
        share(favorite, other);
        share(favorite, recipient);
        share(incoming, owner);
        share(hiddenIncoming, owner);
        branch(favorite, other, true);
        branch(favorite, owner, true);
        branch(favorite, owner, false);
        branch(trashed, owner, true);
        branch(incoming, owner, true);
        entityManager.flush();
        entityManager.clear();
        var statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        var counts = repository.getSidebarCounts(owner.getId());

        assertThat(counts.getDocuments()).isEqualTo(2);
        assertThat(counts.getFavorites()).isEqualTo(1);
        assertThat(counts.getShared()).isEqualTo(1);
        // One document plus three branches, including a branch of the trashed document.
        assertThat(counts.getTrash()).isEqualTo(4);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
        assertThat(statistics.getEntityLoadCount()).isZero();
    }

    @Test
    void returnsZeroCountsForAnEmptyAccount() {
        var owner = user("empty");
        entityManager.flush();

        var counts = repository.getSidebarCounts(owner.getId());

        assertThat(counts.getDocuments()).isZero();
        assertThat(counts.getFavorites()).isZero();
        assertThat(counts.getShared()).isZero();
        assertThat(counts.getTrash()).isZero();
    }

    @Test
    void countsIncomingSharesWhenUserOwnsNoDocuments() {
        var owner = user("owner");
        var recipient = user("recipient");
        share(document(owner, true, false), recipient);
        entityManager.flush();

        var counts = repository.getSidebarCounts(recipient.getId());

        assertThat(counts.getDocuments()).isZero();
        assertThat(counts.getFavorites()).isZero();
        assertThat(counts.getShared()).isEqualTo(1);
        assertThat(counts.getTrash()).isZero();
    }

    private User user(String username) {
        var user = new User();
        user.setUsername(username);
        entityManager.persist(user);
        return user;
    }

    private Document document(User owner, boolean favorite, boolean trashed) {
        var document = new Document();
        document.setOwner(owner);
        document.setFavorite(favorite);
        document.setTrashedAt(trashed ? LocalDateTime.of(2026, 1, 1, 0, 0) : null);
        entityManager.persist(document);
        return document;
    }

    private void share(Document document, User recipient) {
        var share = new SharedDocument();
        share.setDocument(document);
        share.setSharedUser(recipient);
        share.setPermission(Permission.READ_ONLY);
        entityManager.persist(share);
    }

    private void branch(Document document, User owner, boolean trashed) {
        var branch = new Branch();
        branch.setDocument(document);
        branch.setOwner(owner);
        branch.setTrashedAt(trashed ? LocalDateTime.of(2026, 1, 1, 0, 0) : null);
        entityManager.persist(branch);
    }
}
