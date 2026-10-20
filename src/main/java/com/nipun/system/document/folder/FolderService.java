package com.nipun.system.document.folder;

import com.nipun.system.document.base.Document;
import com.nipun.system.document.base.DocumentMapper;
import com.nipun.system.document.base.DocumentRepository;
import com.nipun.system.document.base.dtos.DocumentFilter;
import com.nipun.system.document.base.dtos.DocumentResponse;
import com.nipun.system.document.base.exceptions.DocumentNotFoundException;
import com.nipun.system.document.base.specification.DocumentSpecification;
import com.nipun.system.document.folder.dtos.FolderRequest;
import com.nipun.system.document.folder.dtos.FolderResponse;
import com.nipun.system.document.folder.exceptions.FolderNotFoundException;
import com.nipun.system.shared.dtos.PageResponse;
import com.nipun.system.shared.utils.UserIdUtils;
import com.nipun.system.user.UserRepository;
import lombok.AllArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@AllArgsConstructor
@Service
@Transactional
public class FolderService {
    private static final Logger log = LoggerFactory.getLogger(FolderService.class);
    private final FolderRepository folderRepository;
    private final FolderMapper folderMapper;
    private final UserRepository userRepository;
    private final DocumentRepository documentRepository;
    private final DocumentMapper documentMapper;
    private final DocumentSpecification documentSpecification;

    @Transactional(readOnly = true)
    public List<FolderResponse> getFolders() {
        var userId = UserIdUtils.getUserIdFromContext();
        return folderRepository.findAllByOwnerIdOrderByNameAscIdAsc(userId).stream().map(folderMapper::toDto).toList();
    }

    public FolderResponse createFolder(FolderRequest request) {
        log.debug("Document operation started: operation=createFolder");
        var folder = folderMapper.toEntity(request);

        var userId = UserIdUtils.getUserIdFromContext();
        var user = userRepository.findById(userId).orElseThrow(FolderNotFoundException::new);

        folder.setOwner(user);

        folder = folderRepository.save(folder);
        log.info("Folder created: folderId={}, userId={}", folder.getPublicId(), userId);
        return folderMapper.toDto(folder);
    }

    public FolderResponse createSubFolder(UUID parentFolderPublicId, FolderRequest request) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=createSubFolder, userId={}, parentFolderPublicId={}", userId, parentFolderPublicId);

        var parentFolder = folderRepository.findByPublicIdAndOwnerId(parentFolderPublicId, userId).orElseThrow(FolderNotFoundException::new);

        var folder = folderMapper.toEntity(request);

        folder.setOwner(parentFolder.getOwner());
        parentFolder.addSubFolder(folder);

        folder = folderRepository.save(folder);
        log.info("Subfolder created: folderId={}, parentFolderId={}, userId={}", folder.getPublicId(), parentFolderPublicId, userId);
        return folderMapper.toDto(folder);
    }

    public FolderResponse updateFolder(UUID folderPublicId, FolderRequest request) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=updateFolder, userId={}, folderPublicId={}", userId, folderPublicId);

        var folder = folderRepository.findByPublicIdAndOwnerId(folderPublicId, userId).orElseThrow(FolderNotFoundException::new);

        folder.setName(request.getName());

        folder = folderRepository.save(folder);
        log.info("Folder updated: folderId={}, userId={}", folderPublicId, userId);
        return folderMapper.toDto(folder);
    }

    @Transactional(readOnly = true)
    public PageResponse<DocumentResponse> getAllDocumentList(UUID folderPublicId, DocumentFilter filter, Pageable pageable) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=getAllDocumentList, userId={}, " + "folderPublicId={}, page={}, size={}", userId, folderPublicId, pageable.getPageNumber(), pageable.getPageSize());
        var specification = documentSpecification.buildFolderSpecification(userId, folderPublicId, filter);
        var documents = documentRepository.findAll(specification, pageable);

        return PageResponse.from(documents.map(documentMapper::toDto));
    }

    public DocumentResponse addDocumentToFolder(UUID folderId, UUID documentId) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=addDocumentToFolder, userId={}, folderId={}, documentId={}", userId, folderId, documentId);

        var documents = documentRepository.findByPublicIdAndOwnerId(documentId, userId).orElseThrow(DocumentNotFoundException::new);

        var folder = folderRepository.findByPublicIdAndOwnerId(folderId, userId).orElseThrow(FolderNotFoundException::new);

        folder.addDocument(documents);

        documents = documentRepository.save(documents);
        log.info("Document added to folder: documentId={}, folderId={}, userId={}", documentId, folderId, userId);
        return documentMapper.toDto(documents);
    }

    public DocumentResponse removeDocumentFromFolder(UUID folderId, UUID documentId) {
        var userId = UserIdUtils.getUserIdFromContext();
        var folder = findOwnedFolder(folderId, userId);
        var document = findOwnedDocument(documentId, userId);
        folder.removeDocument(document);
        return documentMapper.toDto(documentRepository.save(document));
    }

    public DocumentResponse moveDocument(UUID folderId, UUID documentId, UUID targetFolderId) {
        var userId = UserIdUtils.getUserIdFromContext();
        var source = findOwnedFolder(folderId, userId);
        var document = findOwnedDocument(documentId, userId);
        var target = findOwnedFolder(targetFolderId, userId);
        source.moveDocument(document, target);
        return documentMapper.toDto(documentRepository.save(document));
    }

    public FolderResponse moveFolder(UUID folderId, UUID parentFolderId) {
        var userId = UserIdUtils.getUserIdFromContext();
        var folder = findOwnedFolder(folderId, userId);
        var parent = parentFolderId == null ? null : findOwnedFolder(parentFolderId, userId);

        folder.moveTo(parent);

        return folderMapper.toDto(folderRepository.save(folder));
    }

    public void removeFolder(UUID folderId) {
        var userId = UserIdUtils.getUserIdFromContext();
        var folder = findOwnedFolder(folderId, userId);
        folder.removeFromParent();

        folderRepository.delete(folder);
    }

    private Folder findOwnedFolder(UUID folderId, Long userId) {
        return folderRepository.findByPublicIdAndOwnerId(folderId, userId).orElseThrow(FolderNotFoundException::new);
    }

    private Document findOwnedDocument(UUID documentId, Long userId) {
        return documentRepository.findByPublicIdAndOwnerId(documentId, userId).orElseThrow(DocumentNotFoundException::new);
    }
}
