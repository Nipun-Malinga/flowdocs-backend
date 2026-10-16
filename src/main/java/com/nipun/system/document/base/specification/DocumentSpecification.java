package com.nipun.system.document.base.specification;

import com.nipun.system.document.Status;
import com.nipun.system.document.base.Document;
import com.nipun.system.document.base.dtos.DocumentFilter;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class DocumentSpecification {

    public static Specification<Document> hasOwnerId(Long ownerId) {
        return (root, query, cb) -> cb.equal(root.get("owner").get("id"), ownerId);
    }

    public static Specification<Document> isNotTrashed() {
        return (root, query, cb) -> cb.isNull(root.get("trashedAt"));
    }

    public static Specification<Document> hasTitle(String title) {
        return (root, query, cb) -> title == null || title.isBlank()
                ? null : cb.like(root.get("title"), "%" + title.toLowerCase() + "%");
    }

    public static Specification<Document> hasStatus(Status status) {
        return (root, query, cb) -> status == null
                ? null : cb.equal(root.get("status"), status);
    }

    public static Specification<Document> isFavorite(Boolean favorite) {
        return (root, query, cb) -> favorite == null
                ? null : cb.equal(root.get("favorite"), favorite);
    }

    public static Specification<Document> hasFolderPublicId(UUID folderPublicId) {
        return (root, query, cb) -> cb.equal(root.get("folder").get("publicId"), folderPublicId);
    }

    public Specification<Document> buildFolderSpecification(
            Long ownerId, UUID folderPublicId, DocumentFilter filter
    ) {
        return buildSpecification(ownerId, filter)
                .and(hasFolderPublicId(folderPublicId));
    }

    public Specification<Document> buildSpecification(Long ownerId, DocumentFilter filter) {
        return hasOwnerId(ownerId)
                .and(isNotTrashed())
                .and(hasTitle(filter.title()))
                .and(hasStatus(filter.status()))
                .and(isFavorite(filter.favorite()));
    }
}
