package com.nipun.system.document.trash.specification;

import com.nipun.system.document.Status;
import com.nipun.system.document.branch.Branch;
import com.nipun.system.document.trash.dtos.TrashedBranchFilter;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class TrashedBranchSpecification {

    public static Specification<Branch> isTrashed() {
        return (root, query, cb) -> cb.isNotNull(root.get("trashedAt"));
    }

    public static Specification<Branch> hasDocumentOwnerId(Long ownerId) {
        return (root, query, cb) -> cb.equal(root.get("document").get("owner").get("id"), ownerId);
    }

    public static Specification<Branch> hasBranchName(String branchName) {
        return (root, query, cb) -> branchName == null || branchName.isBlank()
                ? null : cb.equal(root.get("branchName"), branchName);
    }

    public static Specification<Branch> hasStatus(Status status) {
        return (root, query, cb) -> status == null
                ? null : cb.equal(root.get("status"), status);
    }

    public static Specification<Branch> hasDocumentId(UUID documentId) {
        return (root, query, cb) -> documentId == null
                ? null : cb.equal(root.get("document").get("publicId"), documentId);
    }

    public Specification<Branch> buildSpecification(Long ownerId, TrashedBranchFilter filter) {
        return isTrashed()
                .and(hasDocumentOwnerId(ownerId))
                .and(hasBranchName(filter.branchName()))
                .and(hasStatus(filter.status()))
                .and(hasDocumentId(filter.documentId()));
    }
}
