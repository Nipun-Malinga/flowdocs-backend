package com.nipun.system.document.share.dtos;

import com.nipun.system.document.Status;
import com.nipun.system.document.share.Permission;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Optional filters for documents shared with the current user")
public record SharedDocumentsFilter(
        @Size(max = 255, message = "Title cannot be longer than 255 characters")
        @Schema(description = "Exact document title", example = "Project Plan")
        String title,

        @Schema(description = "Document status", example = "PRIVATE")
        Status status,

        @Schema(description = "Current user's permission on the document", example = "READ_ONLY")
        Permission permission
) {
}
