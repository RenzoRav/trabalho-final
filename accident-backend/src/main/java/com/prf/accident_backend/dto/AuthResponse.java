package com.prf.accident_backend.dto;

public record AuthResponse(

        String token,
        String type,
        UserResponse user

) {
}