package com.nipun.system.document.share;

import com.nipun.system.document.base.dtos.DocumentResponse;
import com.nipun.system.document.share.dtos.ShareDocumentRequest;
import com.nipun.system.document.share.dtos.SharedDocumentFilter;
import com.nipun.system.document.share.dtos.SharedDocumentResponse;
import com.nipun.system.document.share.dtos.SharedDocumentsFilter;
import com.nipun.system.shared.dtos.CountResponse;
import com.nipun.system.shared.dtos.PageResponse;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Slf4j
@AllArgsConstructor
@RestController
@RequestMapping("/api/documents")
@Tag(name = "Share Document", description = "Manage document permissions")
public class SharedDocumentController {

    private final SharedDocumentService sharedDocumentService;

    @RateLimiter(name = "globalLimiter")
    @PostMapping("/{documentId}/share")
    @Operation(summary = "Share document", description = "Share document among user")
    public ResponseEntity<SharedDocumentResponse> shareDocument(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId,
            @RequestBody
            @Valid
            ShareDocumentRequest request
    ) {
        log.debug("Document request received: operation=shareDocument, documentId={}", documentId);
        var sharedDocumentDto = sharedDocumentService.shareDocument(documentId, request);
        return ResponseEntity.ok(sharedDocumentDto);
    }

    @RateLimiter(name = "globalLimiter")
    @GetMapping("/{documentId}/share/users")
    @Operation(summary = "Get all shared users", description = "Get a page of shared users, optionally filtered by username, email, and permission")
    public ResponseEntity<PageResponse<SharedDocumentResponse>> getAllSharedUsers(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId,
            @Valid @ModelAttribute SharedDocumentFilter filter,
            @PageableDefault(size = 20, sort = "id") Pageable pageable
    ) {
        log.debug("Document request received: operation=getAllSharedUsers, documentId={}, page={}, size={}",
                documentId, pageable.getPageNumber(), pageable.getPageSize());
        var sharedUsers = sharedDocumentService.getAllSharedUsers(documentId, filter, pageable);
        return ResponseEntity.ok(sharedUsers);
    }

    @RateLimiter(name = "globalLimiter")
    @GetMapping("/share")
    @Operation(summary = "Get all shared documents", description = "Get a page of documents shared with the user, optionally filtered by title, status, and permission")
    public ResponseEntity<PageResponse<DocumentResponse>> getAllSharedDocumentsWithUser(
            @Valid @ModelAttribute SharedDocumentsFilter filter,
            @PageableDefault(size = 20, sort = "id") Pageable pageable
    ) {
        log.debug("Document request received: operation=getAllSharedDocumentsWithUser, page={}, size={}",
                pageable.getPageNumber(), pageable.getPageSize());
        var paginatedDocuments = sharedDocumentService.getAllSharedDocumentsWithUser(filter, pageable);
        return ResponseEntity.ok(paginatedDocuments);
    }

    @RateLimiter(name = "globalLimiter")
    @PostMapping("/{documentId}/share/remove")
    @Operation(summary = "Remove document access", description = "Remove own document access")
    public ResponseEntity<Void> removeDocumentAccess(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId
    ) {
        log.debug("Document request received: operation=removeDocumentAccess, documentId={}", documentId);
        sharedDocumentService.removeDocumentAccess(documentId);
        return ResponseEntity.noContent().build();
    }

    @RateLimiter(name = "globalLimiter")
    @PostMapping("/{documentId}/share/remove/{sharedUserId}")
    @Operation(summary = "Remove document access", description = "Remove document access as owner")
    public ResponseEntity<Void> removeDocumentAccess(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId,
            @PathVariable(name = "sharedUserId")
            @Parameter(description = "Shared user ID", example = "1")
            Long shardUserId
    ) {
        log.debug("Document request received: operation=removeDocumentAccess, documentId={}, sharedUserId={}",
                documentId, shardUserId);
        sharedDocumentService.removeDocumentAccess(documentId, shardUserId);
        return ResponseEntity.noContent().build();
    }

    @RateLimiter(name = "globalLimiter")
    @GetMapping("/shared/count/user")
    @Operation(summary = "Shared document count", description = "Get shared document count with user")
    public ResponseEntity<CountResponse> getSharedDocumentWithUserCount() {
        log.debug("Document request received: operation=getSharedDocumentWithUserCount");
        return ResponseEntity.ok(sharedDocumentService.getSharedDocumentWithUserCount());
    }
}
