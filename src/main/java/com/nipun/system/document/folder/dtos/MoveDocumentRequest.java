package com.nipun.system.document.folder.dtos;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.UUID;

@Data
public class MoveDocumentRequest {
    @NotNull
    private UUID targetFolderId;
}
