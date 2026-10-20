package com.nipun.system.user;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserDetailsServiceImplTest {
    @Mock
    private UserRepository repository;
    private User user;
    private DaoAuthenticationProvider provider;

    @BeforeEach
    void setUp() {
        var encoder = new BCryptPasswordEncoder(4);
        provider = new DaoAuthenticationProvider(new UserDetailsServiceImpl(repository));
        provider.setPasswordEncoder(encoder);
        user = new User();
        user.setUsername("unchangeable-username");
        user.setEmail("user@example.com");
        user.setPassword(encoder.encode("test-password"));
        user.setRole(Role.USER);
        when(repository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
    }

    @Test
    void authenticatesByEmailWhileKeepingUsernameAndAuthorities() {
        var auth = provider.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(user.getEmail(), "test-password"));

        assertThat(auth.isAuthenticated()).isTrue();
        assertThat(auth.getName()).isEqualTo("unchangeable-username");
        assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_USER");
    }

    @Test
    void springSecurityRejectsLockedUserAndAllowsLoginAfterUnlocking() {
        user.setLocked(true);

        assertThatThrownBy(() -> provider.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(user.getEmail(), "test-password")))
                .isInstanceOf(LockedException.class);

        user.setLocked(false);
        assertThat(provider.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(user.getEmail(), "test-password")).isAuthenticated()).isTrue();
    }
}
