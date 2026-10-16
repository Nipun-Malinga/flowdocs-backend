package com.nipun.system.document.trash;

import com.nipun.system.document.trash.dtos.TrashBranchResponse;
import com.nipun.system.document.trash.dtos.TrashDocumentResponse;
import com.nipun.system.document.trash.dtos.TrashedBranchFilter;
import com.nipun.system.document.trash.dtos.TrashedDocumentFilter;
import com.nipun.system.shared.dtos.CountResponse;
import com.nipun.system.shared.dtos.PageResponse;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/documents/trash")
@Tag(name = "Document Trash", description = "Manage trashed documents in the system")
public class TrashController {

    private final TrashService trashService;

    @RateLimiter(name = "globalLimiter")
    @DeleteMapping("/{documentId}")
    @Operation(summary = "Add to trash", description = "Add entier document to trash")
    public ResponseEntity<Void> addDocumentToTrash(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId
    ) {
        log.debug("Document request received: operation=addDocumentToTrash, documentId={}", documentId);
        trashService.addDocumentToTrash(documentId);
        return ResponseEntity.noContent().build();
    }

    @RateLimiter(name = "globalLimiter")
    @DeleteMapping("/{documentId}/branches/{branchId}")
    @Operation(summary = "Add to trash", description = "Add document branch to trash")
    public ResponseEntity<Void> addBranchToTrash(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId,
            @PathVariable(name = "branchId")
            @Parameter(description = "Document branch ID", example = "8d5177f7-bc39-42b0-84bc-3a945be383c4")
            UUID branchId
    ) {
        log.debug("Document request received: operation=addBranchToTrash, documentId={}, branchId={}",
                documentId, branchId);
        trashService.addBranchToTrash(documentId, branchId);
        return ResponseEntity.noContent().build();
    }

    @RateLimiter(name = "globalLimiter")
    @GetMapping
    @Operation(summary = "All trashed documents", description = "Get a page of user trashed documents, optionally filtered by title and status")
    public ResponseEntity<PageResponse<TrashDocumentResponse>> getAllTrashedDocuments(
            @Valid @ModelAttribute TrashedDocumentFilter filter,
            @PageableDefault(size = 20, sort = "id") Pageable pageable
    ) {
        log.debug("Document request received: operation=getAllTrashedDocuments, page={}, size={}",
                pageable.getPageNumber(), pageable.getPageSize());
        return ResponseEntity.ok(trashService.getAllTrashedDocuments(filter, pageable));
    }

    @RateLimiter(name = "globalLimiter")
    @GetMapping("/branches")
    @Operation(summary = "All trashed branches", description = "Get a page of user trashed branches, optionally filtered by branch name, status, and document")
    public ResponseEntity<PageResponse<TrashBranchResponse>> getAllTrashedBranches(
            @Valid @ModelAttribute TrashedBranchFilter filter,
            @PageableDefault(size = 20, sort = "id") Pageable pageable
    ) {
        log.debug("Document request received: operation=getAllTrashedBranches, page={}, size={}",
                pageable.getPageNumber(), pageable.getPageSize());
        return ResponseEntity.ok(trashService.getAllTrashedBranches(filter, pageable));
    }

    @RateLimiter(name = "globalLimiter")
    @PostMapping("/restore/{documentId}")
    @Operation(summary = "Restore document", description = "Restore trashed document")
    public ResponseEntity<Void> restoreDocument(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId
    ) {
        log.debug("Document request received: operation=restoreDocument, documentId={}", documentId);
        trashService.restoreDocument(documentId);
        return ResponseEntity.ok().build();
    }

    @RateLimiter(name = "globalLimiter")
    @PostMapping("/restore/{documentId}/branches/{branchId}")
    @Operation(summary = "Restore branch", description = "Restore trashed branch")
    public ResponseEntity<Void> restoreBranch(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId,
            @PathVariable(name = "branchId")
            @Parameter(description = "Document branch ID", example = "8d5177f7-bc39-42b0-84bc-3a945be383c4")
            UUID branchId
    ) {
        log.debug("Document request received: operation=restoreBranch, documentId={}, branchId={}",
                documentId, branchId);
        trashService.restoreBranch(documentId, branchId);
        return ResponseEntity.ok().build();
    }

    @RateLimiter(name = "globalLimiter")
    @DeleteMapping("/delete/{documentId}")
    @Operation(summary = "Delete document", description = "Deletes document from the system")
    public ResponseEntity<Void> deleteDocument(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId
    ) {
        log.debug("Document request received: operation=deleteDocument, documentId={}", documentId);
        trashService.deleteDocument(documentId);
        return ResponseEntity.noContent().build();
    }

    @RateLimiter(name = "globalLimiter")
    @DeleteMapping("/delete/{documentId}/branches/{branchId}")
    @Operation(summary = "Delete branch", description = "Delete branch from document")
    public ResponseEntity<Void> deleteBranch(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId,
            @PathVariable(name = "branchId")
            @Parameter(description = "Document branch ID", example = "8d5177f7-bc39-42b0-84bc-3a945be383c4")
            UUID branchId
    ) {
        log.debug("Document request received: operation=deleteBranch, documentId={}, branchId={}",
                documentId, branchId);
        trashService.deleteBranch(documentId, branchId);
        return ResponseEntity.noContent().build();
    }


    @RateLimiter(name = "globalLimiter")
    @GetMapping("/count")
    @Operation(summary = "Trashed document count", description = "Get trashed document count")
    public ResponseEntity<CountResponse> getDocumentCount() {
        log.debug("Document request received: operation=getDocumentCount");
        return ResponseEntity.ok(trashService.getTrashedDocumentCount());
    }

    @RateLimiter(name = "globalLimiter")
    @GetMapping("/branches/count")
    @Operation(summary = "Trashed branches count", description = "Get trashed branches count")
    public ResponseEntity<CountResponse> getBranchesCount() {
        log.debug("Document request received: operation=getBranchesCount");
        return ResponseEntity.ok(trashService.getTrashedBranchesCount());
    }

}
