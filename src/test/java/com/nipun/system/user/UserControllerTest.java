package com.nipun.system.user;

import com.nipun.system.auth.AuthController;
import com.nipun.system.auth.AuthServiceImpl;
import com.nipun.system.shared.config.JwtConfig;
import com.nipun.system.shared.config.SecurityConfig;
import com.nipun.system.shared.entities.Jwt;
import com.nipun.system.shared.filters.JwtAuthenticationFilter;
import com.nipun.system.shared.services.JwtService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {UserController.class, AuthController.class}, properties = "client.url=http://localhost:3000")
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, UserDetailsServiceImpl.class,
        UserService.class, UserMapperImpl.class, AuthServiceImpl.class})
class UserControllerTest {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private PasswordEncoder encoder;
    @MockitoBean
    private UserRepository repository;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private JwtConfig jwtConfig;

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(7L);
        user.setFirstname("John");
        user.setLastname("Smith");
        user.setUsername("original-user");
        user.setEmail("user@example.com");
        user.setRole(Role.USER);
        user.setPassword(encoder.encode("old-password"));
        when(repository.findById(7L)).thenReturn(Optional.of(user));
        when(repository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void selfServiceRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/users/me").contentType(MediaType.APPLICATION_JSON).content(profileJson()))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/users/me/password").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"currentPassword":"old-password","newPassword":"new-password"}"""))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/users/7/lock").contentType(MediaType.APPLICATION_JSON).content("{\"locked\":true}"))
                .andExpect(status().isUnauthorized());
        verify(repository, never()).save(any());
    }

    @Test
    void profileResponseDoesNotExposePassword() throws Exception {
        mvc.perform(get("/api/users/me").with(asUser(Role.USER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.username").value("original-user"))
                .andExpect(jsonPath("$.locked").value(false))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void profileUpdateUsesAuthenticatedUserAndCannotChangeUsernameRoleOrLock() throws Exception {
        mvc.perform(put("/api/users/me").with(asUser(Role.USER)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"firstname":"Jane","lastname":"Smith","email":"new@example.com",
                                 "username":"hijacked","role":"ADMIN","locked":true,"id":999,"password":"hijacked"}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.email").value("new@example.com"))
                .andExpect(jsonPath("$.username").value("original-user"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.locked").value(false));
        assertThat(encoder.matches("old-password", user.getPassword())).isTrue();
        verify(repository, never()).findById(999L);
    }

    @Test
    void invalidProfileAndPasswordReturnBadRequest() throws Exception {
        mvc.perform(put("/api/users/me").with(asUser(Role.USER)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"firstname":"","lastname":"Smith","email":"invalid"}"""))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.email").exists());
        mvc.perform(put("/api/users/me/password").with(asUser(Role.USER)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"currentPassword":"old-password","newPassword":"short"}"""))
                .andExpect(status().isBadRequest());
        verify(repository, never()).save(any());
    }

    @Test
    void emailConflictReturnsConflict() throws Exception {
        when(repository.existsByEmailAndIdNot("new@example.com", 7L)).thenReturn(true);
        mvc.perform(put("/api/users/me").with(asUser(Role.USER)).contentType(MediaType.APPLICATION_JSON).content(profileJson()))
                .andExpect(status().isConflict());
        verify(repository, never()).save(any());
    }

    @Test
    void passwordChangeChecksCurrentPasswordAndReturnsNoContent() throws Exception {
        mvc.perform(put("/api/users/me/password").with(asUser(Role.USER)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"currentPassword":"wrong-password","newPassword":"new-password"}"""))
                .andExpect(status().isUnauthorized());
        verify(repository, never()).save(any());

        mvc.perform(put("/api/users/me/password").with(asUser(Role.USER)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"currentPassword":"old-password","newPassword":"new-password"}"""))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        assertThat(encoder.matches("new-password", user.getPassword())).isTrue();
    }

    @Test
    void ordinaryUserCannotLockOrUnlockAnyAccount() throws Exception {
        for (boolean locked : List.of(true, false)) {
            mvc.perform(put("/api/users/7/lock").with(asUser(Role.USER)).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"locked\":" + locked + "}"))
                    .andExpect(status().isForbidden());
        }
        verify(repository, never()).save(any());
    }

    @Test
    void adminCanLockAndUnlockAndMissingUserReturnsNotFound() throws Exception {
        for (boolean locked : List.of(true, false)) {
            mvc.perform(put("/api/users/7/lock").with(asUser(Role.ADMIN)).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"locked\":" + locked + "}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.locked").value(locked));
            assertThat(user.isAccountNonLocked()).isEqualTo(!locked);
        }
        mvc.perform(put("/api/users/999/lock").with(asUser(Role.ADMIN)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"locked\":true}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void lockStatusIsRequired() throws Exception {
        mvc.perform(put("/api/users/7/lock").with(asUser(Role.ADMIN)).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        verify(repository, never()).save(any());
    }

    @Test
    void bearerTokenStopsWorkingWhileLockedAndWorksAfterUnlock() throws Exception {
        var jwt = mock(Jwt.class);
        when(jwt.getUserId()).thenReturn(7L);
        when(jwtService.parseAccessToken("existing-token")).thenReturn(jwt);

        mvc.perform(get("/api/users/me").header("Authorization", "Bearer existing-token")).andExpect(status().isOk());
        user.setLocked(true);
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer existing-token")).andExpect(status().isUnauthorized());
        user.setLocked(false);
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer existing-token")).andExpect(status().isOk());
        when(repository.findById(7L)).thenReturn(Optional.empty());
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer existing-token")).andExpect(status().isUnauthorized());
    }

    @Test
    void lockedUserCannotLogin() throws Exception {
        user.setLocked(true);
        when(repository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"email":"user@example.com","password":"old-password"}"""))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("User account is locked."));
        verify(jwtService, never()).generateAccessToken(any());
    }

    @Test
    void lockedUserCannotRefresh() throws Exception {
        user.setLocked(true);
        var jwt = mock(Jwt.class);
        when(jwt.getUserId()).thenReturn(7L);
        when(jwtService.parseRefreshToken("existing-refresh")).thenReturn(jwt);
        mvc.perform(post("/api/auth/refresh").cookie(new Cookie("refreshToken", "existing-refresh")))
                .andExpect(status().isUnauthorized());
        verify(jwtService, never()).generateAccessToken(any());
    }

    private RequestPostProcessor asUser(Role role) {
        return authentication(new UsernamePasswordAuthenticationToken(7L, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private String profileJson() {
        return """
                        {"firstname":"Jane","lastname":"Smith","email":"new@example.com"}""";
    }
}
