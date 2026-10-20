package com.nipun.system.user;

import com.nipun.system.user.dtos.ChangePasswordRequest;
import com.nipun.system.user.dtos.UpdateUserRequest;
import com.nipun.system.user.exceptions.EmailAlreadyRegisteredException;
import com.nipun.system.user.exceptions.UserNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserSelfServiceTest {
    @Mock
    private UserRepository repository;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private UserService service;
    private User user;

    @BeforeEach
    void setUp() {
        service = new UserService(repository, encoder, new UserMapperImpl());
        user = new User();
        user.setId(7L);
        user.setUsername("original-user");
        user.setEmail("original@example.com");
        user.setRole(Role.USER);
        user.setPassword(encoder.encode("old-password"));
        when(repository.findById(7L)).thenReturn(Optional.of(user));
    }

    @Test
    void updatesOnlyProfileDetails() {
        var originalPassword = user.getPassword();
        when(repository.save(user)).thenReturn(user);

        var result = service.updateProfile(7L, profileRequest());

        assertThat(result.getFirstname()).isEqualTo("Jane");
        assertThat(result.getLastname()).isEqualTo("Smith");
        assertThat(result.getEmail()).isEqualTo("new@example.com");
        assertThat(result.getUsername()).isEqualTo("original-user");
        assertThat(result.getRole()).isEqualTo(Role.USER);
        assertThat(result.isLocked()).isFalse();
        assertThat(user.getPassword()).isEqualTo(originalPassword);
        verify(repository).existsByEmailAndIdNot("new@example.com", 7L);
    }

    @Test
    void rejectsAnotherUsersEmailBeforeChangingDetails() {
        when(repository.existsByEmailAndIdNot("new@example.com", 7L)).thenReturn(true);

        assertThatThrownBy(() -> service.updateProfile(7L, profileRequest()))
                .isInstanceOf(EmailAlreadyRegisteredException.class);

        assertThat(user.getEmail()).isEqualTo("original@example.com");
        assertThat(user.getFirstname()).isNull();
        verify(repository, never()).save(any());
    }

    @Test
    void allowsKeepingOwnEmail() {
        var request = profileRequest();
        request.setEmail(user.getEmail());
        when(repository.save(user)).thenReturn(user);

        assertThat(service.updateProfile(7L, request).getEmail()).isEqualTo("original@example.com");
        verify(repository).existsByEmailAndIdNot("original@example.com", 7L);
    }

    @Test
    void encodesNewPasswordAfterVerifyingCurrentPassword() {
        service.changePassword(7L, passwordRequest("old-password"));

        assertThat(user.getPassword()).isNotEqualTo("new-password");
        assertThat(encoder.matches("new-password", user.getPassword())).isTrue();
        assertThat(encoder.matches("old-password", user.getPassword())).isFalse();
        verify(repository).save(user);
    }

    @Test
    void incorrectCurrentPasswordDoesNotChangeStoredPassword() {
        var originalPassword = user.getPassword();

        assertThatThrownBy(() -> service.changePassword(7L, passwordRequest("wrong-password")))
                .isInstanceOf(BadCredentialsException.class);

        assertThat(user.getPassword()).isEqualTo(originalPassword);
        verify(repository, never()).save(any());
    }

    @Test
    void lockAndUnlockAreReflectedInUserDetailsAndResponse() {
        when(repository.save(user)).thenReturn(user);
        assertThat(user.isAccountNonLocked()).isTrue();

        assertThat(service.updateAccountLock(7L, true).isLocked()).isTrue();
        assertThat(user.isAccountNonLocked()).isFalse();
        assertThat(service.updateAccountLock(7L, false).isLocked()).isFalse();
        assertThat(user.isAccountNonLocked()).isTrue();
    }

    @Test
    void missingUserCannotBeUpdated() {
        when(repository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateProfile(7L, profileRequest())).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.changePassword(7L, passwordRequest("old-password"))).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.updateAccountLock(7L, true)).isInstanceOf(UserNotFoundException.class);
        verify(repository, never()).save(any());
    }

    private UpdateUserRequest profileRequest() {
        var request = new UpdateUserRequest();
        request.setFirstname("Jane");
        request.setLastname("Smith");
        request.setEmail("new@example.com");
        return request;
    }

    private ChangePasswordRequest passwordRequest(String currentPassword) {
        var request = new ChangePasswordRequest();
        request.setCurrentPassword(currentPassword);
        request.setNewPassword("new-password");
        return request;
    }
}
