package com.prf.accident_backend.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.prf.accident_backend.dto.UserResponse;
import com.prf.accident_backend.dto.UserUpdateRequest;
import com.prf.accident_backend.entity.Role;
import com.prf.accident_backend.entity.User;
import com.prf.accident_backend.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    public List<UserResponse> findAll() {
        return userRepository.findAll().stream()
                .map(UserResponse::from)
                .toList();
    }

    public UserResponse findCurrent(String email) {
        return UserResponse.from(findByEmail(email));
    }

    public UserResponse findById(Long id, String email) {
        User current = findByEmail(email);
        User target = getUser(id);
        checkAccess(current, target);
        return UserResponse.from(target);
    }

    @Transactional
    public UserResponse update(Long id, UserUpdateRequest request, String email) {
        User current = findByEmail(email);
        User target = getUser(id);
        checkAccess(current, target);

        target.setName(request.name().trim());

        if (request.role() != null) {
            if (current.getRole() != Role.ADMIN) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Apenas administradores alteram permissões.");
            }
            if (current.getId().equals(target.getId())
                    && target.getRole() != request.role()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Não é possível alterar sua própria permissão.");
            }
            target.setRole(request.role());
        }

        return UserResponse.from(userRepository.save(target));
    }

    @Transactional
    public void delete(Long id, String email) {
        User current = findByEmail(email);
        User target = getUser(id);

        if (current.getRole() != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado.");
        }
        if (current.getId().equals(target.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Não é possível excluir sua própria conta.");
        }

        target.setActive(false);
        userRepository.save(target);
    }

    private User getUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Usuário não encontrado."));
    }

    private User findByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Usuário não encontrado."));
    }

    private void checkAccess(User current, User target) {
        if (current.getRole() != Role.ADMIN
                && !current.getId().equals(target.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acesso negado.");
        }
    }
}