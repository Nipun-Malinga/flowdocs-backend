package com.nipun.system.document.base;

import com.nipun.system.document.base.dtos.CreateDocumentRequest;
import com.nipun.system.document.base.dtos.DocumentFilter;
import com.nipun.system.document.base.dtos.DocumentResponse;
import com.nipun.system.document.base.dtos.UpdateDocumentRequest;
import com.nipun.system.document.base.exceptions.DocumentNotFoundException;
import com.nipun.system.document.base.specification.DocumentSpecification;
import com.nipun.system.document.permission.PermissionUtils;
import com.nipun.system.document.permission.exceptions.UnauthorizedDocumentException;
import com.nipun.system.document.template.TemplateRepository;
import com.nipun.system.document.template.exceptions.TemplateNotFoundException;
import com.nipun.system.shared.dtos.CountResponse;
import com.nipun.system.shared.dtos.PageResponse;
import com.nipun.system.shared.dtos.PaginatedData;
import com.nipun.system.shared.utils.UserIdUtils;
import com.nipun.system.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@RequiredArgsConstructor
@Service
public class DocumentService {
    private final DocumentRepository documentRepository;
    private final UserRepository userRepository;
    private final DocumentMapper documentMapper;
    private final DocumentSpecification documentSpecification;
    private final TemplateRepository templateRepository;

    @Transactional
    public DocumentResponse createDocument(
            CreateDocumentRequest request
    ) {
        var userId = UserIdUtils.getUserIdFromContext();

        var user = userRepository.findById(userId).orElseThrow();

        var template = templateRepository
                .findById(request.getTemplateId())
                .orElseThrow(TemplateNotFoundException::new);

        var document = DocumentFactory
                .createNewDocument(user, request.getTitle(), request.getStatus(), template);

        document = documentRepository.save(document);

        return documentMapper.toDto(document);
    }

    @PreAuthorize("@documentReadAuthorization.checkDocumentAccess(#documentId)")
    @Transactional(readOnly = true)
    public DocumentResponse getDocument(UUID documentId) {

        var userId = UserIdUtils.getUserIdFromContext();

        var document = documentRepository.findByPublicId(documentId)
                .orElseThrow(DocumentNotFoundException::new);

        if (PermissionUtils.isUnauthorizedUser(userId, document))
            throw new UnauthorizedDocumentException();

        return documentMapper.toDto(document);
    }

    public CountResponse getDocumentCount() {
        var userId = UserIdUtils.getUserIdFromContext();
        return new CountResponse(documentRepository.countAllByOwnerIdAndTrashedIsFalse(userId));
    }

    @Transactional(readOnly = true)
    public PageResponse<DocumentResponse> getAllDocuments(DocumentFilter filter, Pageable pageable) {
        var userId = UserIdUtils.getUserIdFromContext();
        var specification = documentSpecification.buildSpecification(userId, filter);
        var documents = documentRepository.findAll(specification, pageable);

        return PageResponse.from(documents.map(documentMapper::toDto));
    }

    @Transactional(readOnly = true)
    public PaginatedData getAllDocuments(int pageNumber, int size) {
        var userId = UserIdUtils.getUserIdFromContext();

        PageRequest pageRequest = PageRequest.of(pageNumber, size);

        var documents = documentRepository.findAllByOwnerId(userId, pageRequest);

        var documentDtoList = documents
                .getContent()
                .stream()
                .map(documentMapper::toDto)
                .toList();

        return new PaginatedData(
                documentDtoList,
                pageNumber,
                size,
                documents.getTotalPages(),
                documents.getTotalElements(),
                documents.hasNext(),
                documents.hasPrevious()
        );
    }

    @Transactional
    public DocumentResponse updateDocument(UUID documentId, UpdateDocumentRequest request) {

        var userId = UserIdUtils.getUserIdFromContext();

        var document = documentRepository
                .findByPublicIdAndOwnerId(documentId, userId)
                .orElseThrow(DocumentNotFoundException::new);

        document.setTitle(request.getTitle());
        document.setStatus(request.getStatus());

        return documentMapper.toDto(documentRepository.save(document));
    }

    public DocumentResponse toggleFavorite(UUID documentId) {
        var userId = UserIdUtils.getUserIdFromContext();

        var document = documentRepository.findByPublicIdAndOwnerId(documentId, userId).orElseThrow(DocumentNotFoundException::new);

        document.setFavorite(!document.getFavorite());

        return documentMapper.toDto(documentRepository.save(document));
    }

    public CountResponse getDocumentFavoriteCount() {
        var userId = UserIdUtils.getUserIdFromContext();
        return new CountResponse(documentRepository.countAllFavoriteDocumentByUser(userId));
    }
}
