package com.nipun.system.user.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "Change your password by verifying your current password")
public class ChangePasswordRequest {
    @NotBlank(message = "Current password cannot be blank")
    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    private String currentPassword;

    @NotBlank(message = "New password cannot be blank")
    @Size(min = 8, max = 20, message = "Password must have characters between 8 and 20")
    @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
    private String newPassword;
}
