package com.nipun.system.user;

import com.nipun.system.shared.utils.UserIdUtils;
import com.nipun.system.user.dtos.*;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/users")
@Tag(name = "User Controller", description = "Manage users in the system")
public class UserController {
    private final UserService userService;

    @RateLimiter(name = "globalLimiter")
    @PostMapping("/register")
    @Operation(summary = "Register user", description = "Register new user to the system")
    public ResponseEntity<UserResponse> registerUser(
            @RequestBody @Valid RegisterUserRequest request,
            UriComponentsBuilder uriBuilder
    ) {
        var userDto = userService.registerUser(request, Role.USER);

        var uri = uriBuilder
                .path("/api/users/{email}")
                .encode()
                .buildAndExpand(userDto.getEmail())
                .toUri();

        return ResponseEntity.created(uri).body(userDto);
    }

    @RateLimiter(name = "globalLimiter")
    @GetMapping("/find/{email}")
    @Operation(summary = "Find user", description = "Find user based by email")
    public ResponseEntity<UserResponse> findUser(
            @PathVariable(name = "email")
            @Parameter(description = "User email", example = "johndoe@email.com")
            String email
    ) {
        var userDto = userService.findUser(email);
        return ResponseEntity.ok(userDto);
    }

    @RateLimiter(name = "globalLimiter")
    @GetMapping("/me")
    @Operation(summary = "Get my profile")
    public ResponseEntity<UserResponse> getProfile() {
        return ResponseEntity.ok(userService.getProfile(UserIdUtils.getUserIdFromContext()));
    }

    @RateLimiter(name = "globalLimiter")
    @PutMapping("/me")
    @Operation(summary = "Update my profile", description = "Update first name, last name and email. Username is immutable. Use the updated email for future logins.")
    public ResponseEntity<UserResponse> updateProfile(@RequestBody @Valid UpdateUserRequest request) {
        return ResponseEntity.ok(userService.updateProfile(UserIdUtils.getUserIdFromContext(), request));
    }

    @RateLimiter(name = "globalLimiter")
    @PutMapping("/me/password")
    @Operation(summary = "Change my password", description = "Requires the current password. Returns 204 on success, 401 for an incorrect current password.")
    public ResponseEntity<Void> changePassword(@RequestBody @Valid ChangePasswordRequest request) {
        userService.changePassword(UserIdUtils.getUserIdFromContext(), request);
        return ResponseEntity.noContent().build();
    }

    @RateLimiter(name = "globalLimiter")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{userId}/lock")
    @Operation(summary = "Lock or unlock a user", description = "Administrators only. Locked users cannot log in, refresh tokens or use authenticated endpoints.")
    public ResponseEntity<UserResponse> updateAccountLock(
            @PathVariable Long userId,
            @RequestBody @Valid UpdateUserLockRequest request
    ) {
        return ResponseEntity.ok(userService.updateAccountLock(userId, request.getLocked()));
    }

}
