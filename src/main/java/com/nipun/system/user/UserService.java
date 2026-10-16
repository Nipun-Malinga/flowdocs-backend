package com.nipun.system.user;

import com.nipun.system.user.dtos.ChangePasswordRequest;
import com.nipun.system.user.dtos.RegisterUserRequest;
import com.nipun.system.user.dtos.UpdateUserRequest;
import com.nipun.system.user.dtos.UserResponse;
import com.nipun.system.user.exceptions.EmailAlreadyRegisteredException;
import com.nipun.system.user.exceptions.UserNotFoundException;
import com.nipun.system.user.exceptions.UsernameAlreadyExistsException;
import lombok.AllArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@AllArgsConstructor
@Service
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    public UserResponse registerUser(
            RegisterUserRequest request,
            Role role
    ) {
        if (request == null)
            throw new IllegalArgumentException("Register request cannot be null");

        var user = userMapper.toEntity(request);

        if (userRepository.existsByUsername(request.getUsername()))
            throw new UsernameAlreadyExistsException("Username: " + request.getUsername() + " is already registered in system.");

        if (userRepository.existsByEmail(user.getEmail()))
            throw new EmailAlreadyRegisteredException("Email: " + user.getEmail() + " is already registered in system.");

        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setRole(role);

        return userMapper.toDto(userRepository.save(user));
    }

    public User findUser(Long userId) {

        if (userId == null)
            throw new IllegalArgumentException("User ID cannot be null");

        var user = userRepository.findById(userId).orElse(null);

        if (user == null)
            throw new UserNotFoundException("User not found with user id: " + userId);

        return user;
    }

    public UserResponse findUser(String userEmail) {
        if (userEmail == null)
            throw new IllegalArgumentException("User email cannot be null");

        var user = userRepository.findByEmail(userEmail).orElse(null);

        if (user == null)
            throw new UserNotFoundException("User not found with user email: " + userEmail);

        return userMapper.toDto(user);
    }

    public UserResponse getProfile(Long userId) {
        return userMapper.toDto(findUser(userId));
    }

    @Transactional
    public UserResponse updateProfile(Long userId, UpdateUserRequest request) {
        var user = findUser(userId);
        if (userRepository.existsByEmailAndIdNot(request.getEmail(), userId)) {
            throw new EmailAlreadyRegisteredException("Email: " + request.getEmail() + " is already registered in system.");
        }

        user.setFirstname(request.getFirstname());
        user.setLastname(request.getLastname());
        user.setEmail(request.getEmail());
        return userMapper.toDto(userRepository.save(user));
    }

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        var user = findUser(userId);
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new BadCredentialsException("Current password is incorrect.");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse updateAccountLock(Long userId, boolean locked) {
        var user = findUser(userId);
        user.setLocked(locked);
        return userMapper.toDto(userRepository.save(user));
    }

}
