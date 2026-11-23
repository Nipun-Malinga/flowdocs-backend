package com.nipun.system.document.share;

import com.nipun.system.document.base.Document;
import com.nipun.system.document.base.DocumentMapper;
import com.nipun.system.document.base.DocumentRepository;
import com.nipun.system.document.base.dtos.DocumentResponse;
import com.nipun.system.document.base.exceptions.DocumentNotFoundException;
import com.nipun.system.document.permission.PermissionUtils;
import com.nipun.system.document.permission.exceptions.UnauthorizedDocumentException;
import com.nipun.system.document.share.dtos.ShareDocumentRequest;
import com.nipun.system.document.share.dtos.SharedDocumentFilter;
import com.nipun.system.document.share.dtos.SharedDocumentResponse;
import com.nipun.system.document.share.dtos.SharedDocumentsFilter;
import com.nipun.system.document.share.specification.SharedDocumentSpecification;
import com.nipun.system.document.share.specification.SharedDocumentsSpecification;
import com.nipun.system.shared.dtos.CountResponse;
import com.nipun.system.shared.dtos.PageResponse;
import com.nipun.system.shared.dtos.PaginatedData;
import com.nipun.system.shared.utils.UserIdUtils;
import com.nipun.system.user.UserRepository;
import com.nipun.system.user.exceptions.UserNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Slf4j
@RequiredArgsConstructor
@Service
public class SharedDocumentService {
    /** Access levels an owner may grant; UNAUTHORIZED and ADMIN are computed, never stored on a share. */
    private static final Set<Permission> GRANTABLE_PERMISSIONS = EnumSet.of(Permission.READ_ONLY, Permission.READ_WRITE);

    private final DocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final SharedDocumentRepository sharedDocumentRepository;
    private final DocumentMapper documentMapper;
    private final SharedDocumentMapper sharedDocumentMapper;
    private final SharedDocumentFactory sharedDocumentFactory;
    private final SharedDocumentSpecification sharedDocumentSpecification;
    private final SharedDocumentsSpecification sharedDocumentsSpecification;

    @Transactional
    public SharedDocumentResponse shareDocument(UUID documentId, ShareDocumentRequest request) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=shareDocument, userId={}, documentId={}", userId, documentId);

        if (!GRANTABLE_PERMISSIONS.contains(request.getPermission())) {
            log.warn("Document operation rejected: operation=shareDocument, "
                    + "reason=IllegalArgumentException, documentId={}, userId={}, permission={}",
                    documentId, userId, request.getPermission());
            throw new IllegalArgumentException("Permission must be READ_ONLY or READ_WRITE.");
        }

        var document = documentRepository
                .findByPublicIdAndOwnerId(documentId, userId)
                .orElseThrow(DocumentNotFoundException::new);

        if (Objects.equals(request.getUserId(), userId)) {
            log.warn("Document operation rejected: operation=shareDocument, "
                    + "reason=IllegalArgumentException, documentId={}, userId={}",
                    documentId, userId);
            throw new IllegalArgumentException("You cannot share a document with its owner.");
        }

        var sharedUser = userRepository
                .findById(request.getUserId())
                .orElseThrow(UserNotFoundException::new);

        var sharedDocument = sharedDocumentRepository
                .findByDocumentIdAndSharedUserId(document.getId(), sharedUser.getId())
                .orElse(null);

        if (sharedDocument == null) {
            sharedDocument = sharedDocumentFactory.createNewSharedDocument(sharedUser, document);
            document.addSharedDocument(sharedDocument);
        }

        sharedDocument.setPermission(request.getPermission());

        document.setUpdatedAt(LocalDateTime.now());

        documentRepository.save(document);
        log.info("Document sharing saved: documentId={}, userId={}, sharedUserId={}, permission={}",
                documentId, userId, request.getUserId(), request.getPermission());

        return sharedDocumentMapper.toSharedDocumentDto(sharedDocument);
    }

    @PreAuthorize("@documentReadAuthorization.checkDocumentAccess(#documentId)")
    public List<SharedDocumentResponse> getAllSharedUsers(UUID documentId) {
        log.debug("Document operation started: operation=getAllSharedUsers, documentId={}", documentId);
        var document = findAccessibleDocument(documentId);

        return document.getSharedUsers().stream()
                .map(sharedDocumentMapper::toSharedDocumentDto)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("@documentReadAuthorization.checkDocumentAccess(#documentId)")
    public PageResponse<SharedDocumentResponse> getAllSharedUsers(
            UUID documentId, SharedDocumentFilter filter, Pageable pageable
    ) {
        log.debug("Document operation started: operation=getAllSharedUsers, documentId={}, page={}, size={}",
                documentId, pageable.getPageNumber(), pageable.getPageSize());
        var document = findAccessibleDocument(documentId);
        var specification = sharedDocumentSpecification.buildSpecification(document, filter);
        var sharedUsers = sharedDocumentRepository.findAll(specification, pageable);

        return PageResponse.from(sharedUsers.map(sharedDocumentMapper::toSharedDocumentDto));
    }

    private Document findAccessibleDocument(UUID documentId) {
        var userId = UserIdUtils.getUserIdFromContext();
        var document = documentRepository.findByPublicId(documentId).orElseThrow(DocumentNotFoundException::new);

        if (PermissionUtils.isUnauthorizedUser(userId, document)) {
            log.warn("Document operation rejected: operation=findAccessibleDocument, "
                    + "reason=UnauthorizedDocumentException, documentId={}, userId={}",
                    documentId, userId);
            throw new UnauthorizedDocumentException();
        }

        return document;
    }

    public CountResponse getSharedDocumentWithUserCount() {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=getSharedDocumentWithUserCount, userId={}", userId);
        return new CountResponse(sharedDocumentRepository.countAllBySharedUserId(userId));
    }

    @Transactional(readOnly = true)
    public PageResponse<DocumentResponse> getAllSharedDocumentsWithUser(
            SharedDocumentsFilter filter, Pageable pageable
    ) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=getAllSharedDocumentsWithUser, userId={}, page={}, size={}",
                userId, pageable.getPageNumber(), pageable.getPageSize());
        var specification = sharedDocumentsSpecification.buildSpecification(userId, filter);
        var documents = documentRepository.findAll(specification, pageable);

        return PageResponse.from(documents.map(documentMapper::toDto));
    }

    public PaginatedData getAllSharedDocumentsWithUser(int pageNumber, int size) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=getAllSharedDocumentsWithUser, userId={}, "
                + "pageNumber={}, size={}",
                userId, pageNumber, size);

        PageRequest pageRequest = PageRequest.of(pageNumber, size);

        var documentPage = documentRepository.findAllSharedDocumentsWithUser(userId, pageRequest);

        var documentDtoList = documentPage
                .getContent()
                .stream()
                .map(documentMapper::toDto)
                .toList();

        return new PaginatedData(
                documentDtoList,
                pageNumber,
                size,
                documentPage.getTotalPages(),
                documentPage.getTotalElements(),
                documentPage.hasNext(),
                documentPage.hasPrevious()
        );
    }

    public void removeDocumentAccess(UUID documentId) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=removeDocumentAccess, userId={}, documentId={}",
                userId, documentId);

        var sharedDocument = sharedDocumentRepository
                .findByDocumentPublicIdAndSharedUserId(documentId, userId)
                .orElseThrow(UnauthorizedDocumentException::new);

        sharedDocumentRepository.delete(sharedDocument);
        log.info("Own document access removed: documentId={}, userId={}", documentId, userId);
    }

    public void removeDocumentAccess(UUID documentId, Long sharedUserId) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=removeDocumentAccess, userId={}, "
                + "documentId={}, sharedUserId={}",
                userId, documentId, sharedUserId);

        var document = documentRepository
                .findByPublicIdAndOwnerId(documentId, userId)
                .orElseThrow(DocumentNotFoundException::new);

        document.removeSharedUser(sharedUserId);

        documentRepository.save(document);
        log.info("Shared user access removal saved: documentId={}, userId={}, sharedUserId={}",
                documentId, userId, sharedUserId);
    }
}
