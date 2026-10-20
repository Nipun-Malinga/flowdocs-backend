package com.nipun.system.document.folder.dtos;

import lombok.Data;

import java.util.UUID;

@Data
public class MoveFolderRequest {
    // A null parent moves the folder to the root.
    private UUID parentFolderId;
}
