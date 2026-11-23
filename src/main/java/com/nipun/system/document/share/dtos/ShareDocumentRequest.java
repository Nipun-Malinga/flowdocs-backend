package com.nipun.system.document.share.dtos;

import com.nipun.system.document.share.Permission;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "Request object for user permission")
public class ShareDocumentRequest {

    @NotNull(message = "User Id can't be null")
    @Schema(description = "User Id", example = "1")
    private Long userId;

    @NotNull(message = "Permission can't be a null")
    @Schema(description = "Permission type. Only READ_ONLY and READ_WRITE can be granted", examples = {"READ_ONLY", "READ_WRITE"})
    private Permission permission;

}
