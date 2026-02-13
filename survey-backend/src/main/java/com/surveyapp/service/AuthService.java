package com.surveyapp.service;

import com.surveyapp.dto.request.LoginRequest;
import com.surveyapp.dto.request.RegisterRequest;
import com.surveyapp.dto.response.AuthResponse;
import com.surveyapp.dto.response.UserResponse;
import com.surveyapp.entity.Role;
import com.surveyapp.entity.User;
import com.surveyapp.exception.ValidationException;
import com.surveyapp.mapper.UserMapper;
import com.surveyapp.repository.UserRepository;
import com.surveyapp.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final AuthenticationManager authenticationManager;
    private final UserMapper userMapper;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new ValidationException("Username already taken");
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new ValidationException("Email already registered");
        }

        User user = User.builder()
                .username(request.username())
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .role(Role.USER)
                .build();

        userRepository.save(user);

        String token = tokenProvider.generateToken(user.getUsername(), user.getRole().name());
        return new AuthResponse(token, user.getUsername(), user.getRole().name(), tokenProvider.getExpirationMs());
    }

    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password()));

        User user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new ValidationException("Invalid credentials"));

        String token = tokenProvider.generateToken(user.getUsername(), user.getRole().name());
        return new AuthResponse(token, user.getUsername(), user.getRole().name(), tokenProvider.getExpirationMs());
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ValidationException("User not found"));
        return userMapper.toResponse(user);
    }
}
