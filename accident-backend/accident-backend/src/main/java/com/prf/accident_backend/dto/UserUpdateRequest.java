package com.prf.accident_backend.dto;

import com.prf.accident_backend.entity.Role;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UserUpdateRequest(

        @NotBlank @Size(max = 120)
        String name,

        Role role

) {
}