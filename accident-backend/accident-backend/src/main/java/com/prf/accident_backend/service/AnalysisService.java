package com.prf.accident_backend.service;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.prf.accident_backend.dto.AccidentRequest;
import com.prf.accident_backend.dto.AnalysisResponse;
import com.prf.accident_backend.entity.Analysis;
import com.prf.accident_backend.entity.Role;
import com.prf.accident_backend.entity.User;
import com.prf.accident_backend.repository.AnalysisRepository;
import com.prf.accident_backend.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class AnalysisService {
    private final AnalysisRepository analyses;
    private final UserRepository users;
    private final JsonMapper mapper;

    @Transactional
    public AnalysisResponse create(String email, AccidentRequest request) {
        return toResponse(create(findUser(email), request));
    }

    @Transactional(readOnly = true)
    public List<AnalysisResponse> findAll(String email) {
        User user = findUser(email);
        List<Analysis> visible = user.getRole() == Role.ADMIN
                ? analyses.findByDeletedAtIsNullOrderByIdDesc()
                : analyses.findByUser_IdAndDeletedAtIsNullOrderByIdDesc(user.getId());
        return visible.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public AnalysisResponse findById(Long id, String email) {
        return toResponse(findReadable(id, findUser(email)));
    }

    @Transactional
    public AnalysisResponse update(Long id, String email, AccidentRequest request) {
        Analysis analysis = findOwnedForUpdate(id, findUser(email));
        analysis.setRequestData(mapper.writeValueAsString(request));
        return toResponse(analysis);
    }

    @Transactional
    public void delete(Long id, String email) {
        Analysis analysis = findOwnedForUpdate(id, findUser(email));
        analysis.setDeletedAt(Instant.now());
    }

    User findUser(String email) {
        return users.findByEmail(email).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Usuário não encontrado."));
    }

    Analysis create(User user, AccidentRequest request) {
        Analysis analysis = new Analysis();
        analysis.setUser(user);
        analysis.setRequestData(mapper.writeValueAsString(request));
        return analyses.save(analysis);
    }

    Analysis findReadable(Long id, User user) {
        Analysis analysis = analyses.findByIdAndDeletedAtIsNull(id).orElseThrow(this::notFound);
        if (user.getRole() != Role.ADMIN && !ownedBy(analysis, user)) {
            throw notFound();
        }
        return analysis;
    }

    Analysis findOwnedForUpdate(Long id, User user) {
        Analysis analysis = analyses.findActiveForUpdate(id).orElseThrow(this::notFound);
        if (!ownedBy(analysis, user)) {
            throw notFound();
        }
        return analysis;
    }

    AccidentRequest readRequest(Analysis analysis) {
        return mapper.readValue(analysis.getRequestData(), AccidentRequest.class);
    }

    private AnalysisResponse toResponse(Analysis analysis) {
        return new AnalysisResponse(analysis.getId(), analysis.getUser().getId(),
                readRequest(analysis), analysis.getCreatedAt());
    }

    private boolean ownedBy(Analysis analysis, User user) {
        return analysis.getUser().getId().equals(user.getId());
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Análise não encontrada.");
    }
}
