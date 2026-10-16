package com.nipun.system.user.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "Lock or unlock a user account (administrators only)")
public class UpdateUserLockRequest {
    @NotNull(message = "Locked status is required")
    private Boolean locked;
}
