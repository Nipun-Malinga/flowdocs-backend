package com.nipun.system.document.trash.dtos;

import com.nipun.system.document.Status;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

import java.util.UUID;

@Schema(description = "Optional filters for trashed branches of documents owned by the current user")
public record TrashedBranchFilter(
        @Size(max = 255, message = "Branch name cannot be longer than 255 characters")
        @Schema(description = "Exact branch name", example = "draft")
        String branchName,

        @Schema(description = "Branch status", example = "PRIVATE")
        Status status,

        @Schema(description = "Document public ID", example = "bfb8777b-59bd-422b-8132-d1f64b09590d")
        UUID documentId
) {
}
