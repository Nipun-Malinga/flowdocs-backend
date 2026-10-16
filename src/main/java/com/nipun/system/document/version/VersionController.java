package com.nipun.system.document.version;

import com.nipun.system.document.base.dtos.ContentResponse;
import com.nipun.system.document.diff.dtos.DiffResponse;
import com.nipun.system.document.version.dtos.CreateVersionRequest;
import com.nipun.system.document.version.dtos.VersionFilter;
import com.nipun.system.document.version.dtos.VersionResponse;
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
@Tag(name = "Document Versions", description = "Manage document versions in the system")
public class VersionController {

    private final VersionService versionService;

    @RateLimiter(name = "default")
    @PostMapping("/{documentId}/branches/{branchId}/versions")
    @Operation(summary = "Create version", description = "Creates a version from specific document branch")
    public ResponseEntity<VersionResponse> createNewVersion(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId,
            @PathVariable(name = "branchId")
            @Parameter(description = "Document branch ID", example = "8d5177f7-bc39-42b0-84bc-3a945be383c4")
            UUID branchId,
            @Valid @RequestBody
            CreateVersionRequest request
    ) {
        log.debug("Document request received: operation=createNewVersion, documentId={}, branchId={}",
                documentId, branchId);
        var newVersion = versionService.createNewVersion(documentId, branchId, request.getTitle(), request.getStatus());
        return ResponseEntity.ok(newVersion);
    }

    @RateLimiter(name = "default")
    @GetMapping("/{documentId}/versions")
    @Operation(summary = "Get all document versions", description = "Get a page of document versions, optionally filtered by title, status, and branch")
    public ResponseEntity<PageResponse<VersionResponse>> getAllDocumentVersions(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId,
            @Valid @ModelAttribute VersionFilter filter,
            @PageableDefault(size = 20, sort = "id") Pageable pageable
    ) {
        log.debug("Document request received: operation=getAllDocumentVersions, documentId={}, page={}, size={}",
                documentId, pageable.getPageNumber(), pageable.getPageSize());
        var paginatedVersions = versionService
                .getAllDocumentVersions(documentId, filter, pageable);
        return ResponseEntity.ok(paginatedVersions);
    }

    @RateLimiter(name = "default")
    @GetMapping("/{documentId}/versions/{versionId}")
    @Operation(summary = "Get document version content", description = "Get document version content by document ID and version ID")
    public ResponseEntity<ContentResponse> getDocumentVersionContent(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId,
            @Parameter(description = "Document version ID", example = "d361bae1-01ee-4392-811c-57b9593c2460")
            @PathVariable(name = "versionId")
            UUID versionId
    ) {
        log.debug("Document request received: operation=getDocumentVersionContent, documentId={}, versionId={}",
                documentId, versionId);
        var versionContentDto = versionService.getVersionContent(documentId, versionId);
        return ResponseEntity.ok(versionContentDto);
    }

    @RateLimiter(name = "globalLimiter")
    @GetMapping("/{documentId}/versions/diffs")
    @Operation(summary = "Compare Diffs", description = "Compare document version diffs")
    public ResponseEntity<DiffResponse> getVersionDiffs(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId,
            @RequestParam(name = "base-version")
            @Parameter(description = "Base version ID", example = "d361bae1-01ee-4392-811c-57b9593c2460")
            UUID base,
            @RequestParam(name = "compare-version")
            @Parameter(description = "Comparing version ID", example = "be0ff390-f94a-42d1-922a-893feae4aa0a")
            UUID compare
    ) {
        log.debug("Document request received: operation=getVersionDiffs, documentId={}, base={}, compare={}",
                documentId, base, compare);
        var diffResponseDto = versionService.getVersionDiffs(documentId, base, compare);
        return ResponseEntity.ok(diffResponseDto);
    }

    @RateLimiter(name = "globalLimiter")
    @PostMapping("/{documentId}/branches/{branchId}/merge/versions/{versionId}")
    @Operation(summary = "Restore to specific", description = "Restore document to the specific version")
    public ResponseEntity<Void> mergeVersionToBranch(
            @PathVariable(name = "documentId")
            @Parameter(description = "The ID of the document", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
            UUID documentId,
            @PathVariable(name = "branchId")
            @Parameter(description = "Document branch ID", example = "d361bae1-01ee-4392-811c-57b9593c2460")
            UUID branchId,
            @PathVariable(name = "versionId")
            @Parameter(description = "Document version ID", example = "d361bae1-01ee-4392-811c-57b9593c2460")
            UUID versionId
    ) {
        log.debug("Document request received: operation=mergeVersionToBranch, documentId={}, branchId={}, versionId={}",
                documentId, branchId, versionId);
        versionService.mergeVersionToBranch(documentId, branchId, versionId);
        return ResponseEntity.noContent().build();
    }
}
