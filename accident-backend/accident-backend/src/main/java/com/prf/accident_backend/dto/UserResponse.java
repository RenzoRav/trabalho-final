package com.prf.accident_backend.dto;

import java.time.Instant;

import com.prf.accident_backend.entity.Role;
import com.prf.accident_backend.entity.User;

public record UserResponse(

        Long id,
        String name,
        String email,
        Role role,
        boolean active,
        Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.getCreatedAt());
    }
}