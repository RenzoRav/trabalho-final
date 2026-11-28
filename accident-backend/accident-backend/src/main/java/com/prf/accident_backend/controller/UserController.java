package com.prf.accident_backend.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.prf.accident_backend.dto.UserResponse;
import com.prf.accident_backend.dto.UserUpdateRequest;
import com.prf.accident_backend.service.UserService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public ResponseEntity<List<UserResponse>> findAll() {

        return ResponseEntity.ok(
                userService.findAll()
        );
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(
            Principal principal) {

        return ResponseEntity.ok(
                userService.findCurrent(principal.getName())
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> findById(
            @PathVariable Long id,
            Principal principal) {

        return ResponseEntity.ok(
                userService.findById(
                        id,
                        principal.getName()
                )
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<UserResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UserUpdateRequest request,
            Principal principal) {

        return ResponseEntity.ok(
                userService.update(
                        id,
                        request,
                        principal.getName()
                )
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            Principal principal) {

        userService.delete(
                id,
                principal.getName()
        );

        return ResponseEntity.noContent().build();
    }
}