package com.nipun.system.document.permission;

import com.nipun.system.document.Status;
import com.nipun.system.document.base.Document;
import com.nipun.system.document.base.DocumentRepository;
import com.nipun.system.document.base.exceptions.DocumentNotFoundException;
import com.nipun.system.document.branch.BranchRepository;
import com.nipun.system.document.branch.exceptions.BranchNotFoundException;
import com.nipun.system.document.permission.exceptions.UnauthorizedDocumentException;
import com.nipun.system.document.version.VersionRepository;
import com.nipun.system.document.version.exceptions.VersionNotFoundException;
import com.nipun.system.shared.utils.UserIdUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Uncached permission checks for reads protected by {@code @PreAuthorize}.
 * Method security runs before the cache interceptor, including on cache hits.
 */
@RequiredArgsConstructor
@Component("documentReadAuthorization")
@Transactional(readOnly = true)
public class DocumentReadAuthorization {
    private final DocumentRepository documentRepository;
    private final BranchRepository branchRepository;
    private final VersionRepository versionRepository;

    public boolean checkDocumentAccess(UUID documentId) {
        return requireDocumentAccess(findDocument(documentId));
    }

    public boolean checkBranchDiffAccess(UUID documentId, UUID base, UUID compare) {
        var document = findDocument(documentId);
        var baseBranch = branchRepository.findByPublicIdAndDocumentId(base, document.getId())
                .orElseThrow(BranchNotFoundException::new);
        var compareBranch = branchRepository.findByPublicIdAndDocumentId(compare, document.getId())
                .orElseThrow(BranchNotFoundException::new);

        if (document.getStatus() == Status.PUBLIC
                && baseBranch.getStatus() == Status.PUBLIC && compareBranch.getStatus() == Status.PUBLIC)
            return true;

        return requireDocumentAccess(document);
    }

    public boolean checkVersionAccess(UUID documentId, UUID versionId) {
        var document = findDocument(documentId);
        var version = versionRepository.findDocumentBranchVersion(versionId, document.getId())
                .orElseThrow(VersionNotFoundException::new);

        if (version.getStatus() == Status.PUBLIC)
            return true;

        return requireDocumentAccess(document);
    }

    public boolean checkVersionDiffAccess(UUID documentId, UUID base, UUID compare) {
        var document = findDocument(documentId);
        var baseVersion = versionRepository.findDocumentBranchVersion(base, document.getId())
                .orElseThrow(VersionNotFoundException::new);
        var compareVersion = versionRepository.findDocumentBranchVersion(compare, document.getId())
                .orElseThrow(VersionNotFoundException::new);

        if (baseVersion.getStatus() == Status.PUBLIC && compareVersion.getStatus() == Status.PUBLIC)
            return true;

        return requireDocumentAccess(document);
    }

    private Document findDocument(UUID documentId) {
        return documentRepository.findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);
    }

    private boolean requireDocumentAccess(Document document) {
        if (PermissionUtils.isUnauthorizedUser(UserIdUtils.getUserIdFromContext(), document))
            throw new UnauthorizedDocumentException();

        return true;
    }
}
