package com.nipun.system.document.folder;

import com.nipun.system.document.base.dtos.DocumentFilter;
import com.nipun.system.document.base.dtos.DocumentResponse;
import com.nipun.system.document.folder.dtos.FolderRequest;
import com.nipun.system.document.folder.dtos.FolderResponse;
import com.nipun.system.document.folder.dtos.MoveDocumentRequest;
import com.nipun.system.document.folder.dtos.MoveFolderRequest;
import com.nipun.system.shared.dtos.PageResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/documents")
public class FolderController {
    private static final Logger log = LoggerFactory.getLogger(FolderController.class);
    public final FolderService folderService;

    @GetMapping("/folders")
    public ResponseEntity<List<FolderResponse>> getFolders() {
        return ResponseEntity.ok(folderService.getFolders());
    }

    @PostMapping("/folders")
    public ResponseEntity<FolderResponse> createFolder(
            @RequestBody @Valid FolderRequest request,
            UriComponentsBuilder uriBuilder
    ) {
        log.debug("Document request received: operation=createFolder");
        var folderResponse = folderService.createFolder(request);
        var uri = uriBuilder.path("/api/documents/folders/{folderId}")
                .buildAndExpand(folderResponse.getId())
                .toUri();
        return ResponseEntity.created(uri).body(folderResponse);
    }

    @PostMapping("/folders/{folderId}")
    public ResponseEntity<FolderResponse> createSubFolder(
            @PathVariable(name = "folderId") UUID parentFolderPublicId,
            @RequestBody @Valid FolderRequest request,
            UriComponentsBuilder uriBuilder
    ) {
        log.debug("Document request received: operation=createSubFolder, parentFolderPublicId={}",
                parentFolderPublicId);
        var folderResponse = folderService.createSubFolder(parentFolderPublicId, request);
        var uri = uriBuilder.path("/api/documents/folders/{folderId}")
                .buildAndExpand(folderResponse.getId())
                .toUri();
        return ResponseEntity.created(uri).body(folderResponse);
    }

    @PatchMapping("/folders/{folderId}")
    public ResponseEntity<FolderResponse> updateFolder(
            @PathVariable(name = "folderId") UUID parentFolderPublicId,
            @RequestBody @Valid FolderRequest request
    ) {
        log.debug("Document request received: operation=updateFolder, folderId={}", parentFolderPublicId);
        var folderResponse = folderService.updateFolder(parentFolderPublicId, request);
        return ResponseEntity.ok(folderResponse);
    }

    @GetMapping("/folders/{folderId}")
    public ResponseEntity<PageResponse<DocumentResponse>> getAllDocumentsByFolder(
            @PathVariable(name = "folderId") UUID folderPublicId,
            @Valid @ModelAttribute DocumentFilter filter,
            @PageableDefault(size = 20, sort = "id") Pageable pageable
    ) {
        log.debug("Document request received: operation=getAllDocumentsByFolder, folderPublicId={}, page={}, size={}",
                folderPublicId, pageable.getPageNumber(), pageable.getPageSize());
        var documentDtoList = folderService.getAllDocumentList(folderPublicId, filter, pageable);
        return ResponseEntity.ok(documentDtoList);
    }

    @PostMapping("/{documentId}/folders/{folderId}")
    public ResponseEntity<DocumentResponse> addDocumentToFolder(
            @PathVariable(name = "folderId") UUID folderId,
            @PathVariable(name = "documentId") UUID documentId
    ) {
        log.debug("Document request received: operation=addDocumentToFolder, folderId={}, documentId={}",
                folderId, documentId);
        var documentDto = folderService.addDocumentToFolder(folderId, documentId);
        return ResponseEntity.ok(documentDto);
    }

    @DeleteMapping("/{documentId}/folders/{folderId}")
    public ResponseEntity<DocumentResponse> removeDocumentFromFolder(
            @PathVariable UUID folderId,
            @PathVariable UUID documentId
    ) {
        return ResponseEntity.ok(folderService.removeDocumentFromFolder(folderId, documentId));
    }

    @PatchMapping("/{documentId}/folders/{folderId}/move")
    public ResponseEntity<DocumentResponse> moveDocument(
            @PathVariable UUID folderId,
            @PathVariable UUID documentId,
            @RequestBody @Valid MoveDocumentRequest request
    ) {
        return ResponseEntity.ok(folderService.moveDocument(folderId, documentId, request.getTargetFolderId()));
    }

    @PatchMapping("/folders/{folderId}/move")
    public ResponseEntity<FolderResponse> moveFolder(
            @PathVariable UUID folderId,
            @RequestBody @Valid MoveFolderRequest request
    ) {
        return ResponseEntity.ok(folderService.moveFolder(folderId, request.getParentFolderId()));
    }

    @DeleteMapping("/folders/{folderId}")
    public ResponseEntity<Void> removeFolder(@PathVariable UUID folderId) {
        folderService.removeFolder(folderId);
        return ResponseEntity.noContent().build();
    }
}
