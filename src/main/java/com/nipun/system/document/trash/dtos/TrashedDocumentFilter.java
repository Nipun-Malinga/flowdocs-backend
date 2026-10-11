package com.nipun.system.document.trash.dtos;

import com.nipun.system.document.Status;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Optional filters for trashed documents owned by the current user")
public record TrashedDocumentFilter(
        @Size(max = 255, message = "Title cannot be longer than 255 characters")
        @Schema(description = "Exact document title", example = "Project Plan")
        String title,

        @Schema(description = "Document status", example = "PRIVATE")
        Status status
) {
}
