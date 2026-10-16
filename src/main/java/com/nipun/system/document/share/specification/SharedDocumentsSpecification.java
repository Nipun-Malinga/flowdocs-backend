package com.nipun.system.document.share.specification;

import com.nipun.system.document.Status;
import com.nipun.system.document.base.Document;
import com.nipun.system.document.share.Permission;
import com.nipun.system.document.share.dtos.SharedDocumentsFilter;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

@Component
public class SharedDocumentsSpecification {

    public static Specification<Document> isNotTrashed() {
        return (root, query, cb) -> cb.isNull(root.get("trashedAt"));
    }

    public static Specification<Document> isSharedWithUser(Long userId, Permission permission) {
        return (root, query, cb) -> {
            var sharedDocument = root.join("sharedDocuments");
            var sharedWithUser = cb.equal(sharedDocument.get("sharedUser").get("id"), userId);

            return permission == null ? sharedWithUser : cb.and(
                    sharedWithUser,
                    cb.equal(sharedDocument.get("permission"), permission)
            );
        };
    }

    public static Specification<Document> hasTitle(String title) {
        return (root, query, cb) -> title == null || title.isBlank()
                ? null : cb.equal(root.get("title"), title);
    }

    public static Specification<Document> hasStatus(Status status) {
        return (root, query, cb) -> status == null
                ? null : cb.equal(root.get("status"), status);
    }

    public Specification<Document> buildSpecification(Long userId, SharedDocumentsFilter filter) {
        return isNotTrashed()
                .and(isSharedWithUser(userId, filter.permission()))
                .and(hasTitle(filter.title()))
                .and(hasStatus(filter.status()));
    }
}
