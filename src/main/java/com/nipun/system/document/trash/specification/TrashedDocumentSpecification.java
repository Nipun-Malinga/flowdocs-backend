package com.nipun.system.document.trash.specification;

import com.nipun.system.document.Status;
import com.nipun.system.document.base.Document;
import com.nipun.system.document.trash.dtos.TrashedDocumentFilter;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

@Component
public class TrashedDocumentSpecification {

    public static Specification<Document> isTrashed() {
        return (root, query, cb) -> cb.isNotNull(root.get("trashedAt"));
    }

    public static Specification<Document> hasOwnerId(Long ownerId) {
        return (root, query, cb) -> cb.equal(root.get("owner").get("id"), ownerId);
    }

    public static Specification<Document> hasTitle(String title) {
        return (root, query, cb) -> title == null || title.isBlank()
                ? null : cb.equal(root.get("title"), title);
    }

    public static Specification<Document> hasStatus(Status status) {
        return (root, query, cb) -> status == null
                ? null : cb.equal(root.get("status"), status);
    }

    public Specification<Document> buildSpecification(Long ownerId, TrashedDocumentFilter filter) {
        return isTrashed()
                .and(hasOwnerId(ownerId))
                .and(hasTitle(filter.title()))
                .and(hasStatus(filter.status()));
    }
}
