package com.nipun.system.document.branch;

import com.nipun.system.document.Status;
import com.nipun.system.document.base.DocumentRepository;
import com.nipun.system.document.base.dtos.ContentResponse;
import com.nipun.system.document.base.exceptions.DocumentNotFoundException;
import com.nipun.system.document.branch.dtos.BranchFilter;
import com.nipun.system.document.branch.dtos.BranchResponse;
import com.nipun.system.document.branch.exceptions.BranchNotFoundException;
import com.nipun.system.document.branch.exceptions.CollaborativeDocumentException;
import com.nipun.system.document.branch.exceptions.BranchTitleAlreadyExistsException;
import com.nipun.system.document.branch.specification.BranchSpecification;
import com.nipun.system.document.diff.DiffUtils;
import com.nipun.system.document.diff.dtos.DiffResponse;
import com.nipun.system.document.permission.PermissionUtils;
import com.nipun.system.document.permission.exceptions.UnauthorizedDocumentException;
import com.nipun.system.shared.dtos.CountResponse;
import com.nipun.system.shared.dtos.PageResponse;
import com.nipun.system.shared.dtos.PaginatedData;
import com.nipun.system.shared.utils.UserIdUtils;
import com.nipun.system.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@RequiredArgsConstructor
@Service
public class BranchService {
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;
    private final DocumentRepository documentRepository;
    private final BranchMapper branchMapper;
    private final BranchSpecification branchSpecification;
    private final DiffUtils diffUtils;

    @Transactional
    public BranchResponse createBranch(UUID documentId, UUID branchId, String branchName) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=createBranch, userId={}, documentId={}, branchId={}",
                userId, documentId, branchId);
        var user = userRepository.findById(userId).orElseThrow();

        var document = documentRepository
                .findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        PermissionUtils.checkUserCanWrite(userId, document);

        if (branchRepository.existsByBranchNameAndDocumentId(branchName, document.getId())) {
            log.warn("Document operation rejected: operation=createBranch, "
                    + "reason=BranchTitleAlreadyExistsException, documentId={}, branchId={}, userId={}",
                    documentId, branchId, userId);
            throw new BranchTitleAlreadyExistsException();
        }

        var baseBranch = branchRepository
                .findByPublicIdAndDocumentId(branchId, document.getId())
                .orElseThrow(BranchNotFoundException::new);

        var newBranch = BranchFactory.createNewBranch(document, branchName, baseBranch.getBranchContent(), user);

        newBranch = branchRepository.save(newBranch);
        log.info("Branch created: documentId={}, branchId={}, baseBranchId={}, userId={}",
                documentId, newBranch.getPublicId(), branchId, userId);
        return branchMapper.toDto(newBranch);
    }

    @Transactional(readOnly = true)
    public PageResponse<BranchResponse> getAllBranches(UUID documentId, BranchFilter filter, Pageable pageable) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=getAllBranches, userId={}, documentId={}, page={}, size={}",
                userId, documentId, pageable.getPageNumber(), pageable.getPageSize());
        var document = documentRepository.findByPublicId(documentId).orElseThrow(DocumentNotFoundException::new);

        if (PermissionUtils.isUnauthorizedUser(userId, document)) {
            log.warn("Document operation rejected: operation=getAllBranches, "
                    + "reason=UnauthorizedDocumentException, documentId={}, userId={}",
                    documentId, userId);
            throw new UnauthorizedDocumentException();
        }

        var specification = branchSpecification.buildSpecification(document.getId(), filter);
        var branches = branchRepository.findAll(specification, pageable);

        return PageResponse.from(branches.map(branchMapper::toDto));
    }

    @Transactional(readOnly = true)
    public PaginatedData getAllBranches(UUID documentId, int pageNumber, int size) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=getAllBranches, userId={}, documentId={}, "
                + "pageNumber={}, size={}",
                userId, documentId, pageNumber, size);

        var document = documentRepository
                .findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        if (PermissionUtils.isUnauthorizedUser(userId, document)) {
            log.warn("Document operation rejected: operation=getAllBranches, "
                    + "reason=UnauthorizedDocumentException, documentId={}, userId={}",
                    documentId, userId);
            throw new UnauthorizedDocumentException();
        }

        PageRequest pageRequest = PageRequest.of(pageNumber, size);

        var branches = branchRepository
                .findAllByDocumentId(document.getId(), pageRequest);

        var branchDtoList = branches.getContent()
                .stream()
                .map(branchMapper::toDto)
                .toList();

        return new PaginatedData(
                branchDtoList,
                branches.getNumber(),
                branches.getSize(),
                branches.getTotalPages(),
                branches.getTotalElements(),
                branches.hasNext(),
                branches.hasPrevious()
        );
    }

    @Transactional(readOnly = true)
    public CountResponse getAllBranchCount(UUID documentId) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=getAllBranchCount, userId={}, documentId={}",
                userId, documentId);

        var document = documentRepository
                .findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        if (PermissionUtils.isUnauthorizedUser(userId, document)) {
            log.warn("Document operation rejected: operation=getAllBranchCount, "
                    + "reason=UnauthorizedDocumentException, documentId={}, userId={}",
                    documentId, userId);
            throw new UnauthorizedDocumentException();
        }

        return new CountResponse(branchRepository.countAllByDocumentId(document.getId()));
    }

    @PreAuthorize("@documentReadAuthorization.checkDocumentAccess(#documentId)")
    @Transactional(readOnly = true)
    public ContentResponse getBranchContent(UUID documentId, UUID branchId) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=getBranchContent, userId={}, documentId={}, branchId={}",
                userId, documentId, branchId);

        var document = documentRepository
                .findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        var branch = branchRepository
                .findByPublicIdAndDocumentId(branchId, document.getId())
                .orElseThrow(BranchNotFoundException::new);


        if (PermissionUtils.isUnauthorizedUser(userId, document)) {
            log.warn("Document operation rejected: operation=getBranchContent, "
                    + "reason=UnauthorizedDocumentException, documentId={}, branchId={}, userId={}",
                    documentId, branchId, userId);
            throw new UnauthorizedDocumentException();
        }

        return new ContentResponse(branch.getBranchContent());
    }

    @Transactional
    public ContentResponse updateBranchContent(UUID documentId, UUID branchId, String content) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=updateBranchContent, userId={}, documentId={}, branchId={}",
                userId, documentId, branchId);

        var document = documentRepository
                .findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        PermissionUtils.checkUserCanWrite(userId, document);

        if (document.isSharedDocument()) {
            log.warn("Document operation rejected: operation=updateBranchContent, "
                    + "reason=CollaborativeDocumentException, documentId={}, branchId={}, userId={}",
                    documentId, branchId, userId);
            throw new CollaborativeDocumentException();
        }

        var branch = branchRepository
                .findByPublicIdAndDocumentId(branchId, document.getId())
                .orElseThrow(BranchNotFoundException::new);

        branch.replaceContent(content);

        branchRepository.save(branch);
        log.info("Branch content updated: documentId={}, branchId={}, userId={}", documentId, branchId, userId);

        return new ContentResponse(branch.getBranchContent());
    }

    @PreAuthorize("@documentReadAuthorization.checkBranchDiffAccess(#documentId, #base, #compare)")
    @Transactional(readOnly = true)
    public DiffResponse getBranchDiffs(UUID documentId, UUID base, UUID compare) {
        log.debug("Document operation started: operation=getBranchDiffs, documentId={}, base={}, compare={}",
                documentId, base, compare);
        var document = documentRepository
                .findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        var baseBranch = branchRepository
                .findByPublicIdAndDocumentId(base, document.getId())
                .orElseThrow(BranchNotFoundException::new);

        var compareBranch = branchRepository
                .findByPublicIdAndDocumentId(compare, document.getId())
                .orElseThrow(BranchNotFoundException::new);

        if (document.getStatus() == Status.PUBLIC
                && baseBranch.getStatus() == Status.PUBLIC && compareBranch.getStatus() == Status.PUBLIC)
            return diffUtils.buildDiffResponse(baseBranch.getBranchContent(), compareBranch.getBranchContent());

        var userId = UserIdUtils.getUserIdFromContext();

        if (PermissionUtils.isUnauthorizedUser(userId, document)) {
            log.warn("Document operation rejected: operation=getBranchDiffs, "
                    + "reason=UnauthorizedDocumentException, documentId={}, base={}, compare={}, userId={}",
                    documentId, base, compare, userId);
            throw new UnauthorizedDocumentException();
        }

        return diffUtils.buildDiffResponse(baseBranch.getBranchContent(), compareBranch.getBranchContent());
    }

    @Transactional
    public void mergeBranches(UUID documentId, UUID branchId, UUID mergeBranchId) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=mergeBranches, userId={}, documentId={}, "
                + "branchId={}, mergeBranchId={}",
                userId, documentId, branchId, mergeBranchId);

        var document = documentRepository
                .findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        PermissionUtils.checkUserCanWrite(userId, document);

        if (document.isSharedDocument()) {
            log.warn("Document operation rejected: operation=mergeBranches, "
                    + "reason=CollaborativeDocumentException, documentId={}, branchId={}, userId={}",
                    documentId, branchId, userId);
            throw new CollaborativeDocumentException();
        }

        var baseBranch = branchRepository
                .findByPublicIdAndDocumentId(branchId, document.getId())
                .orElseThrow(BranchNotFoundException::new);

        var mergeBranch = branchRepository
                .findByPublicIdAndDocumentId(mergeBranchId, document.getId())
                .orElseThrow(BranchNotFoundException::new);

        baseBranch.replaceContent(mergeBranch.getBranchContent());

        branchRepository.save(baseBranch);
        log.info("Branches merged: documentId={}, targetBranchId={}, sourceBranchId={}, userId={}",
                documentId, branchId, mergeBranchId, userId);
    }
}
