package com.nipun.system.document.share.specification;

import com.nipun.system.document.base.Document;
import com.nipun.system.document.share.Permission;
import com.nipun.system.document.share.SharedDocument;
import com.nipun.system.document.share.dtos.SharedDocumentFilter;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

@Component
public class SharedDocumentSpecification {

    public static Specification<SharedDocument> hasDocumentId(Long documentId) {
        return (root, query, cb) -> cb.equal(root.get("document").get("id"), documentId);
    }

    public static Specification<SharedDocument> hasUsername(String username) {
        return (root, query, cb) -> username == null || username.isBlank()
                ? null : cb.equal(root.get("sharedUser").get("username"), username);
    }

    public static Specification<SharedDocument> hasEmail(String email) {
        return (root, query, cb) -> email == null || email.isBlank()
                ? null : cb.equal(root.get("sharedUser").get("email"), email);
    }

    public static Specification<SharedDocument> hasPermission(Permission permission) {
        return (root, query, cb) -> permission == null
                ? null : cb.equal(root.get("permission"), permission);
    }

    public Specification<SharedDocument> buildSpecification(Document document, SharedDocumentFilter filter) {
        return hasDocumentId(document.getId())
                .and(hasUsername(filter.username()))
                .and(hasEmail(filter.email()))
                .and(hasPermission(filter.permission()));
    }
}
