package com.nipun.system.document.crdt;

import com.nipun.system.document.base.dtos.ContentResponse;
import com.nipun.system.document.base.dtos.UpdateContentRequest;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Service-to-service endpoints used by the Hocuspocus CRDT server to load and persist
 * collaborative documents. Protected by {@link InternalSecretFilter}; never exposed publicly.
 */
@Hidden
@AllArgsConstructor
@RestController
@RequestMapping("/api/internal/crdt/documents/{documentId}/branches/{branchId}")
public class CrdtInternalController {

    private final CrdtService crdtService;

    @GetMapping
    public ResponseEntity<ContentResponse> getContent(
            @PathVariable UUID documentId,
            @PathVariable UUID branchId
    ) {
        return ResponseEntity.ok(crdtService.getContent(documentId, branchId));
    }

    @PutMapping
    public ResponseEntity<Void> updateContent(
            @PathVariable UUID documentId,
            @PathVariable UUID branchId,
            @Valid @RequestBody UpdateContentRequest request
    ) {
        crdtService.updateContent(documentId, branchId, request.getContent());
        return ResponseEntity.noContent().build();
    }
}
