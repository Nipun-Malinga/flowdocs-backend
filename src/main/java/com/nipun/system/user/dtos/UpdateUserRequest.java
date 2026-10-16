package com.nipun.system.user.dtos;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "Replace your profile details. Username cannot be changed.")
public class UpdateUserRequest {
    @NotBlank(message = "First name cannot be blank")
    @Size(min = 3, max = 10, message = "First name must have characters between 3 and 10")
    private String firstname;

    @NotBlank(message = "Last name cannot be blank")
    @Size(min = 3, max = 10, message = "Last name must have characters between 3 and 10")
    private String lastname;

    @NotBlank(message = "Email cannot be blank")
    @Email(message = "Invalid email format")
    @Size(max = 255, message = "Email must have at most 255 characters")
    private String email;
}
