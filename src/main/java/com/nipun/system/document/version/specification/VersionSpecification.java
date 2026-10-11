package com.nipun.system.document.version.specification;

import com.nipun.system.document.Status;
import com.nipun.system.document.version.Version;
import com.nipun.system.document.version.dtos.VersionFilter;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class VersionSpecification {

    public static Specification<Version> hasDocumentId(Long documentId) {
        return (root, query, cb) -> cb.equal(root.get("branch").get("document").get("id"), documentId);
    }

    public static Specification<Version> hasTitle(String title) {
        return (root, query, cb) -> title == null || title.isBlank()
                ? null : cb.equal(root.get("versionTitle"), title);
    }

    public static Specification<Version> hasStatus(Status status) {
        return (root, query, cb) -> status == null
                ? null : cb.equal(root.get("status"), status);
    }

    public static Specification<Version> hasBranchId(UUID branchId) {
        return (root, query, cb) -> branchId == null
                ? null : cb.equal(root.get("branch").get("publicId"), branchId);
    }

    public Specification<Version> buildSpecification(Long documentId, VersionFilter filter) {
        return hasDocumentId(documentId)
                .and(hasTitle(filter.title()))
                .and(hasStatus(filter.status()))
                .and(hasBranchId(filter.branchId()));
    }
}
