package com.prf.accident_backend.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.prf.accident_backend.dto.UserResponse;
import com.prf.accident_backend.dto.UserUpdateRequest;
import com.prf.accident_backend.service.UserService;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    @ApiResponse(responseCode = "200", description = "Contas cadastradas", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden")
    public ResponseEntity<List<UserResponse>> findAll() {

        return ResponseEntity.ok(
                userService.findAll()
        );
    }

    @GetMapping("/me")
    @ApiResponse(responseCode = "200", description = "Conta autenticada", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
    public ResponseEntity<UserResponse> me(
            Principal principal) {

        return ResponseEntity.ok(
                userService.findCurrent(principal.getName())
        );
    }

    @GetMapping("/{id}")
    @ApiResponse(responseCode = "200", description = "Conta encontrada", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest")
    @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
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
    @ApiResponse(responseCode = "200", description = "Conta atualizada", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest")
    @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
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
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ApiResponse(responseCode = "204", description = "Conta desativada", content = @Content)
    @ApiResponse(responseCode = "400", ref = "#/components/responses/BadRequest")
    @ApiResponse(responseCode = "403", ref = "#/components/responses/Forbidden")
    @ApiResponse(responseCode = "404", ref = "#/components/responses/NotFound")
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
