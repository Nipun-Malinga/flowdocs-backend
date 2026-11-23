package com.nipun.system.document.crdt;

import com.nipun.system.document.base.dtos.ContentResponse;
import com.nipun.system.document.branch.Branch;
import com.nipun.system.document.branch.BranchRepository;
import com.nipun.system.document.branch.exceptions.BranchNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Content access for the Hocuspocus CRDT server. Callers are authenticated with the
 * internal shared secret, so no per-user permission checks happen here; the CRDT server
 * authorizes each user against the permissions endpoint before joining them to a room.
 */
@RequiredArgsConstructor
@Service
public class CrdtService {
    private final BranchRepository branchRepository;

    @Transactional(readOnly = true)
    public ContentResponse getContent(UUID documentId, UUID branchId) {
        return new ContentResponse(findActiveBranch(documentId, branchId).getBranchContent());
    }

    @Transactional
    public void updateContent(UUID documentId, UUID branchId, String content) {
        // Managed entity: dirty checking flushes the change on commit.
        findActiveBranch(documentId, branchId).replaceContent(content);
    }

    private Branch findActiveBranch(UUID documentId, UUID branchId) {
        return branchRepository
                .findActiveByPublicIds(documentId, branchId)
                .orElseThrow(BranchNotFoundException::new);
    }
}
