package com.nipun.system.document.base.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "Request object for update document content")
public class UpdateContentRequest {

    @NotNull(message = "Content can't be null")
    @Schema(description = "Content of the document", example = "Hello everyone")
    private String content;
}
