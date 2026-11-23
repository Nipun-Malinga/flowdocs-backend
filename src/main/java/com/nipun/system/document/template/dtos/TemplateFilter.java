package com.nipun.system.document.template.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

@Schema(description = "Optional filters for document templates")
public record TemplateFilter(
        @Size(max = 30, message = "Title cannot be longer than 30 characters")
        @Schema(description = "Exact template title", example = "Meeting notes")
        String title,

        @Schema(description = "Which templates to include. Defaults to ALL (system + personal)",
                examples = {"ALL", "SYSTEM", "PERSONAL"})
        TemplateScope scope
) {
}
