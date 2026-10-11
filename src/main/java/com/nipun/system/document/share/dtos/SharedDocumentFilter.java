package com.nipun.system.document.share.dtos;

import com.nipun.system.document.share.Permission;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

@Schema(description = "Optional filters for users sharing a document")
public record SharedDocumentFilter(
        @Size(max = 100, message = "Username cannot be longer than 100 characters")
        @Schema(description = "Exact username", example = "johndoe")
        String username,

        @Size(max = 255, message = "Email cannot be longer than 255 characters")
        @Email(message = "Invalid email format")
        @Schema(description = "Exact email address", example = "johndoe@email.com")
        String email,

        @Schema(description = "Document permission", example = "READ_ONLY")
        Permission permission
) {
}
