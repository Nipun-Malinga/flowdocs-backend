package com.nipun.system.document.trash;

import com.nipun.system.document.base.DocumentMapper;
import com.nipun.system.document.base.DocumentRepository;
import com.nipun.system.document.base.exceptions.DocumentNotFoundException;
import com.nipun.system.document.branch.BranchMapper;
import com.nipun.system.document.branch.BranchRepository;
import com.nipun.system.document.branch.exceptions.BranchNotFoundException;
import com.nipun.system.document.permission.PermissionUtils;
import com.nipun.system.document.trash.dtos.TrashBranchResponse;
import com.nipun.system.document.trash.dtos.TrashDocumentResponse;
import com.nipun.system.document.trash.dtos.TrashedBranchFilter;
import com.nipun.system.document.trash.dtos.TrashedDocumentFilter;
import com.nipun.system.document.trash.exceptions.TrashNotFoundException;
import com.nipun.system.document.trash.exceptions.UnauthorizedBranchDeletionException;
import com.nipun.system.document.trash.specification.TrashedBranchSpecification;
import com.nipun.system.document.trash.specification.TrashedDocumentSpecification;
import com.nipun.system.shared.dtos.CountResponse;
import com.nipun.system.shared.dtos.PageResponse;
import com.nipun.system.shared.exceptions.UnauthorizedOperationException;
import com.nipun.system.shared.utils.UserIdUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@RequiredArgsConstructor
@Service
public class TrashService {

    private final DocumentRepository documentRepository;
    private final BranchRepository branchRepository;
    private final DocumentMapper documentMapper;
    private final BranchMapper branchMapper;
    private final TrashedDocumentSpecification trashedDocumentSpecification;
    private final TrashedBranchSpecification trashedBranchSpecification;

    @Transactional
    public void addDocumentToTrash(UUID documentId) {
        var userId = UserIdUtils.getUserIdFromContext();

        var document = documentRepository
                .findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        if (!PermissionUtils.isOwner(userId, document)) {
            throw new AccessDeniedException("Only the document owner can move this document to trash");
        }

        document.setTrashed(true);

        documentRepository.save(document);
    }

    @Transactional
    public void addBranchToTrash(UUID documentId, UUID branchId) {
        var userId = UserIdUtils.getUserIdFromContext();

        var branch = branchRepository
                .findByPublicIdAndDocumentPublicId(branchId, documentId)
                .orElseThrow(BranchNotFoundException::new);

        if (!PermissionUtils.isOwner(userId, branch.getDocument())) {
            throw new AccessDeniedException("Only the document owner can move this branch to trash");
        }

        if (branch.getBranchName().equals("main"))
            throw new UnauthorizedBranchDeletionException("You cannot delete main branch");

        branch.setTrashed(true);

        branchRepository.save(branch);
    }

    @Transactional(readOnly = true)
    public PageResponse<TrashDocumentResponse> getAllTrashedDocuments(
            TrashedDocumentFilter filter, Pageable pageable
    ) {
        var userId = UserIdUtils.getUserIdFromContext();
        var specification = trashedDocumentSpecification.buildSpecification(userId, filter);
        var trashList = documentRepository.findAll(specification, pageable);

        return PageResponse.from(trashList.map(trash -> new TrashDocumentResponse(
                trash.getId(), documentMapper.toDto(trash), LocalDateTime.now()
        )));
    }

    @Transactional(readOnly = true)
    public PageResponse<TrashBranchResponse> getAllTrashedBranches(
            TrashedBranchFilter filter, Pageable pageable
    ) {
        var userId = UserIdUtils.getUserIdFromContext();
        var specification = trashedBranchSpecification.buildSpecification(userId, filter);
        var trashList = branchRepository.findAll(specification, pageable);

        return PageResponse.from(trashList.map(trash -> new TrashBranchResponse(
                trash.getId(), branchMapper.toDto(trash), LocalDateTime.now()
        )));
    }

    @Transactional
    public void restoreDocument(UUID documentId) {
        handleDocumentAction(documentId, ActionType.RESTORE);
    }

    @Transactional
    public void restoreBranch(UUID documentId, UUID branchId) {
        handleBranchAction(documentId, branchId, ActionType.RESTORE);
    }

    @Transactional
    public void deleteDocument(UUID documentId) {
        handleDocumentAction(documentId, ActionType.DELETE);
    }

    @Transactional
    public void deleteBranch(UUID documentId, UUID branchId) {
        handleBranchAction(documentId, branchId, ActionType.DELETE);
    }

    public CountResponse getTrashedDocumentCount() {
        var userId = UserIdUtils.getUserIdFromContext();
        return new CountResponse(documentRepository.countAllByTrashedIsTrueAndOwnerId(userId));
    }

    public CountResponse getTrashedBranchesCount() {
        var userId = UserIdUtils.getUserIdFromContext();
        return new CountResponse(branchRepository.countAllByTrashedIsTrueAndDocumentOwnerId(userId));
    }

    private void handleDocumentAction(UUID documentId, ActionType action) {
        var userId = UserIdUtils.getUserIdFromContext();

        var document = documentRepository.findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        if (!PermissionUtils.isOwner(userId, document)) {
            throw new UnauthorizedOperationException();
        }

        switch (action) {
            case RESTORE -> {
                document.setTrashed(false);
                documentRepository.save(document);
            }
            case DELETE -> {
                if (!document.isTrashed())
                    throw new TrashNotFoundException("Document is not in trash");

                documentRepository.delete(document);
            }
        }
    }

    private void handleBranchAction(UUID documentId, UUID branchId, ActionType action) {
        var userId = UserIdUtils.getUserIdFromContext();

        var branch = branchRepository
                .findByPublicIdAndDocumentPublicId(branchId, documentId)
                .orElseThrow(BranchNotFoundException::new);

        if (!PermissionUtils.isOwner(userId, branch.getDocument())) {
            throw new UnauthorizedOperationException();
        }

        switch (action) {
            case RESTORE -> {
                branch.setTrashed(false);
                branchRepository.save(branch);
            }
            case DELETE -> {
                if (branch.getBranchName().equals("main"))
                    throw new UnauthorizedBranchDeletionException("You cannot delete main branch");

                if (!branch.isTrashed())
                    throw new TrashNotFoundException("Branch is not in trash");

                branchRepository.delete(branch);
            }
        }
    }

    private enum ActionType {
        RESTORE, DELETE
    }
}
