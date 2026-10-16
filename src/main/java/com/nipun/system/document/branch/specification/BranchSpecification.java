package com.nipun.system.document.branch.specification;

import com.nipun.system.document.Status;
import com.nipun.system.document.branch.Branch;
import com.nipun.system.document.branch.dtos.BranchFilter;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

@Component
public class BranchSpecification {

    public static Specification<Branch> hasDocumentId(Long documentId) {
        return (root, query, cb) -> cb.equal(root.get("document").get("id"), documentId);
    }

    public static Specification<Branch> isNotTrashed() {
        return (root, query, cb) -> cb.and(
                cb.isNull(root.get("trashedAt")),
                cb.isNull(root.get("document").get("trashedAt"))
        );
    }

    public static Specification<Branch> hasBranchName(String branchName) {
        return (root, query, cb) -> branchName == null || branchName.isBlank()
                ? null : cb.equal(root.get("branchName"), branchName);
    }

    public static Specification<Branch> hasStatus(Status status) {
        return (root, query, cb) -> status == null
                ? null : cb.equal(root.get("status"), status);
    }

    public Specification<Branch> buildSpecification(Long documentId, BranchFilter filter) {
        return hasDocumentId(documentId)
                .and(isNotTrashed())
                .and(hasBranchName(filter.branchName()))
                .and(hasStatus(filter.status()));
    }
}
