package com.nipun.system.document.branch.dtos;

import com.nipun.system.document.Status;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Optional filters for document branches")
public record BranchFilter(
        @Size(max = 255, message = "Branch name cannot be longer than 255 characters")
        @Schema(description = "Exact branch name", example = "draft")
        String branchName,

        @Schema(description = "Branch status", example = "PRIVATE")
        Status status
) {
}
