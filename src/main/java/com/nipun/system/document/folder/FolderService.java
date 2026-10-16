package com.nipun.system.document.folder;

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
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@AllArgsConstructor
@Service
public class FolderService {
    private final FolderRepository folderRepository;
    private final FolderMapper folderMapper;
    private final UserRepository userRepository;
    private final DocumentRepository documentRepository;
    private final DocumentMapper documentMapper;
    private final DocumentSpecification documentSpecification;

    public FolderResponse createFolder(FolderRequest request) {
        log.debug("Document operation started: operation=createFolder");
        var folder = folderMapper.toEntity(request);

        var userId = UserIdUtils.getUserIdFromContext();
        var user = userRepository.findById(userId).orElseThrow(FolderNotFoundException::new);

        folder.setPublicId(UUID.randomUUID());
        folder.setOwner(user);
        folder.setCreatedAt(LocalDateTime.now());

        folder = folderRepository.save(folder);
        log.info("Folder created: folderId={}, userId={}", folder.getPublicId(), userId);
        return folderMapper.toDto(folder);
    }

    public FolderResponse createSubFolder(UUID parentFolderPublicId, FolderRequest request) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=createSubFolder, userId={}, parentFolderPublicId={}",
                userId, parentFolderPublicId);

        var parentFolder = folderRepository.findByPublicIdAndOwnerId(parentFolderPublicId, userId).orElseThrow(FolderNotFoundException::new);

        var folder = folderMapper.toEntity(request);
        folder.setPublicId(UUID.randomUUID());
        folder.setOwner(parentFolder.getOwner());
        parentFolder.addSubFolder(folder);
        folder.setCreatedAt(LocalDateTime.now());

        folder = folderRepository.save(folder);
        log.info("Subfolder created: folderId={}, parentFolderId={}, userId={}",
                folder.getPublicId(), parentFolderPublicId, userId);
        return folderMapper.toDto(folder);
    }

    public FolderResponse updateFolder(UUID folderPublicId, FolderRequest request) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=updateFolder, userId={}, folderPublicId={}",
                userId, folderPublicId);

        var folder = folderRepository.findByPublicIdAndOwnerId(folderPublicId, userId).orElseThrow(FolderNotFoundException::new);

        folder.setName(request.getName());

        folder = folderRepository.save(folder);
        log.info("Folder updated: folderId={}, userId={}", folderPublicId, userId);
        return folderMapper.toDto(folder);
    }

    @Transactional(readOnly = true)
    public PageResponse<DocumentResponse> getAllDocumentList(
            UUID folderPublicId, DocumentFilter filter, Pageable pageable
    ) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=getAllDocumentList, userId={}, "
                + "folderPublicId={}, page={}, size={}",
                userId, folderPublicId, pageable.getPageNumber(), pageable.getPageSize());
        var specification = documentSpecification.buildFolderSpecification(userId, folderPublicId, filter);
        var documents = documentRepository.findAll(specification, pageable);

        return PageResponse.from(documents.map(documentMapper::toDto));
    }

    public DocumentResponse addDocumentToFolder(UUID folderId, UUID documentId) {
        var userId = UserIdUtils.getUserIdFromContext();
        log.debug("Document operation started: operation=addDocumentToFolder, userId={}, folderId={}, documentId={}",
                userId, folderId, documentId);

        var documents = documentRepository.findByPublicIdAndOwnerId(documentId, userId).orElseThrow(DocumentNotFoundException::new);

        var folder = folderRepository.findByPublicIdAndOwnerId(folderId, userId).orElseThrow(FolderNotFoundException::new);

        documents.setFolder(folder);

        documents = documentRepository.save(documents);
        log.info("Document added to folder: documentId={}, folderId={}, userId={}", documentId, folderId, userId);
        return documentMapper.toDto(documents);
    }
}
