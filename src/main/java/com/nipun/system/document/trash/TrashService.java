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
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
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
        log.debug("Document operation started: operation=addDocumentToTrash, userId={}, documentId={}",
                userId, documentId);

        var document = documentRepository
                .findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        if (!PermissionUtils.isOwner(userId, document)) {
            log.warn("Document operation rejected: operation=addDocumentToTrash, "
                    + "reason=AccessDeniedException, documentId={}, userId={}",
                    documentId, userId);
            throw new AccessDeniedException("Only the document owner can move this document to trash");
        }

        document.setTrashed(true);

        documentRepository.save(document);
        log.info("Document moved to trash: documentId={}, userId={}", documentId, userId);
    }

    @Transactional
    public void addBranchToTrash(UUID documentId, UUID branchId) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=addBranchToTrash, userId={}, documentId={}, branchId={}",
                userId, documentId, branchId);

        var branch = branchRepository
                .findByPublicIdAndDocumentPublicId(branchId, documentId)
                .orElseThrow(BranchNotFoundException::new);

        if (!PermissionUtils.isOwner(userId, branch.getDocument())) {
            log.warn("Document operation rejected: operation=addBranchToTrash, "
                    + "reason=AccessDeniedException, documentId={}, branchId={}, userId={}",
                    documentId, branchId, userId);
            throw new AccessDeniedException("Only the document owner can move this branch to trash");
        }

        if (branch.getBranchName().equals("main")) {
            log.warn("Document operation rejected: operation=addBranchToTrash, "
                    + "reason=UnauthorizedBranchDeletionException, documentId={}, branchId={}, userId={}",
                    documentId, branchId, userId);
            throw new UnauthorizedBranchDeletionException("You cannot delete main branch");
        }

        branch.setTrashed(true);

        branchRepository.save(branch);
        log.info("Branch moved to trash: documentId={}, branchId={}, userId={}", documentId, branchId, userId);
    }

    @Transactional(readOnly = true)
    public PageResponse<TrashDocumentResponse> getAllTrashedDocuments(
            TrashedDocumentFilter filter, Pageable pageable
    ) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=getAllTrashedDocuments, userId={}, page={}, size={}",
                userId, pageable.getPageNumber(), pageable.getPageSize());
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
        log.debug("Document operation started: operation=getAllTrashedBranches, userId={}, page={}, size={}",
                userId, pageable.getPageNumber(), pageable.getPageSize());
        var specification = trashedBranchSpecification.buildSpecification(userId, filter);
        var trashList = branchRepository.findAll(specification, pageable);

        return PageResponse.from(trashList.map(trash -> new TrashBranchResponse(
                trash.getId(), branchMapper.toDto(trash), LocalDateTime.now()
        )));
    }

    @Transactional
    public void restoreDocument(UUID documentId) {
        log.debug("Document operation started: operation=restoreDocument, documentId={}", documentId);
        handleDocumentAction(documentId, ActionType.RESTORE);
    }

    @Transactional
    public void restoreBranch(UUID documentId, UUID branchId) {
        log.debug("Document operation started: operation=restoreBranch, documentId={}, branchId={}",
                documentId, branchId);
        handleBranchAction(documentId, branchId, ActionType.RESTORE);
    }

    @Transactional
    public void deleteDocument(UUID documentId) {
        log.debug("Document operation started: operation=deleteDocument, documentId={}", documentId);
        handleDocumentAction(documentId, ActionType.DELETE);
    }

    @Transactional
    public void deleteBranch(UUID documentId, UUID branchId) {
        log.debug("Document operation started: operation=deleteBranch, documentId={}, branchId={}",
                documentId, branchId);
        handleBranchAction(documentId, branchId, ActionType.DELETE);
    }

    public CountResponse getTrashedDocumentCount() {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=getTrashedDocumentCount, userId={}", userId);
        return new CountResponse(documentRepository.countAllByTrashedIsTrueAndOwnerId(userId));
    }

    public CountResponse getTrashedBranchesCount() {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=getTrashedBranchesCount, userId={}", userId);
        return new CountResponse(branchRepository.countAllByTrashedIsTrueAndDocumentOwnerId(userId));
    }

    private void handleDocumentAction(UUID documentId, ActionType action) {
        var userId = UserIdUtils.getUserIdFromContext();

        var document = documentRepository.findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        if (!PermissionUtils.isOwner(userId, document)) {
            log.warn("Document operation rejected: operation=handleDocumentAction, "
                    + "reason=UnauthorizedOperationException, documentId={}, userId={}, action={}",
                    documentId, userId, action);
            throw new UnauthorizedOperationException();
        }

        switch (action) {
            case RESTORE -> {
                document.setTrashed(false);
                documentRepository.save(document);
                log.info("Document restored: documentId={}, userId={}", documentId, userId);
            }
            case DELETE -> {
                if (!document.isTrashed()) {
                    log.warn("Document deletion rejected: documentId={}, userId={}, reason=not_in_trash",
                            documentId, userId);
                    throw new TrashNotFoundException("Document is not in trash");
                }

                documentRepository.delete(document);
                log.info("Document permanently deleted: documentId={}, userId={}", documentId, userId);
            }
        }
    }

    private void handleBranchAction(UUID documentId, UUID branchId, ActionType action) {
        var userId = UserIdUtils.getUserIdFromContext();

        var branch = branchRepository
                .findByPublicIdAndDocumentPublicId(branchId, documentId)
                .orElseThrow(BranchNotFoundException::new);

        if (!PermissionUtils.isOwner(userId, branch.getDocument())) {
            log.warn("Document operation rejected: operation=handleBranchAction, "
                    + "reason=UnauthorizedOperationException, documentId={}, branchId={}, userId={}, action={}",
                    documentId, branchId, userId, action);
            throw new UnauthorizedOperationException();
        }

        switch (action) {
            case RESTORE -> {
                branch.setTrashed(false);
                branchRepository.save(branch);
                log.info("Branch restored: documentId={}, branchId={}, userId={}", documentId, branchId, userId);
            }
            case DELETE -> {
                if (branch.getBranchName().equals("main")) {
                    log.warn("Branch deletion rejected: documentId={}, branchId={}, userId={}, reason=main_branch",
                            documentId, branchId, userId);
                    throw new UnauthorizedBranchDeletionException("You cannot delete main branch");
                }

                if (!branch.isTrashed()) {
                    log.warn("Branch deletion rejected: documentId={}, branchId={}, userId={}, reason=not_in_trash",
                            documentId, branchId, userId);
                    throw new TrashNotFoundException("Branch is not in trash");
                }

                branchRepository.delete(branch);
                log.info("Branch permanently deleted: documentId={}, branchId={}, userId={}",
                        documentId, branchId, userId);
            }
        }
    }

    private enum ActionType {
        RESTORE, DELETE
    }
}
