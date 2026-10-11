package com.nipun.system.document.version.dtos;

import com.nipun.system.document.Status;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

import java.util.UUID;

@Schema(description = "Optional filters for document versions")
public record VersionFilter(
        @Size(max = 255, message = "Title cannot be longer than 255 characters")
        @Schema(description = "Exact version title", example = "Initial version")
        String title,

        @Schema(description = "Version status", example = "PUBLIC")
        Status status,

        @Schema(description = "Branch public ID", example = "8d5177f7-bc39-42b0-84bc-3a945be383c4")
        UUID branchId
) {
}
