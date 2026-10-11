package com.nipun.system.document.folder;

import com.nipun.system.document.folder.dtos.FolderRequest;
import com.nipun.system.document.folder.dtos.FolderResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface FolderMapper {
    Folder toEntity(FolderRequest request);

    @Mapping(target = "id", source = "publicId")
    @Mapping(target = "parentFolderId", source = "parentFolder.publicId")
    FolderResponse toDto(Folder folder);
}
