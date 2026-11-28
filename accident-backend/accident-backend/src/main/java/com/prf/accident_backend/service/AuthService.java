package com.prf.accident_backend.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.prf.accident_backend.dto.AuthResponse;
import com.prf.accident_backend.dto.LoginRequest;
import com.prf.accident_backend.dto.RegisterRequest;
import com.prf.accident_backend.dto.UserResponse;
import com.prf.accident_backend.entity.Role;
import com.prf.accident_backend.entity.User;
import com.prf.accident_backend.repository.UserRepository;
import com.prf.accident_backend.security.JwtService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthResponse register(RegisterRequest request) {

        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmail(email)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "E-mail já cadastrado."
            );
        }

        if (request.password()
                .getBytes(StandardCharsets.UTF_8).length > 72) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Senha excede o tamanho permitido."
            );
        }

        User user = new User();

        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPassword(
                passwordEncoder.encode(request.password())
        );
        user.setRole(Role.USER);

        user = userRepository.saveAndFlush(user);

        return new AuthResponse(
                jwtService.generateToken(user.getEmail()),
                "Bearer",
                UserResponse.from(user)
        );
    }

    public AuthResponse login(LoginRequest request) {

        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmail(email)
                .orElseThrow(this::invalidCredentials);

        if (!user.isActive()
                || request.password()
                        .getBytes(StandardCharsets.UTF_8).length > 72
                || !passwordEncoder.matches(
                        request.password(),
                        user.getPassword()
                )) {

            throw invalidCredentials();
        }

        return new AuthResponse(
                jwtService.generateToken(user.getEmail()),
                "Bearer",
                UserResponse.from(user)
        );
    }

    private ResponseStatusException invalidCredentials() {

        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "E-mail ou senha inválidos."
        );
    }
}