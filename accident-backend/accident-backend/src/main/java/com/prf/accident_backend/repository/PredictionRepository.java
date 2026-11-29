package com.prf.accident_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.prf.accident_backend.entity.Prediction;

import jakarta.persistence.LockModeType;

public interface PredictionRepository extends JpaRepository<Prediction, Long>, JpaSpecificationExecutor<Prediction> {
    List<Prediction> findByAnalysis_IdOrderByCreatedAtDescIdDesc(Long analysisId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select prediction from Prediction prediction where prediction.id = :id")
    Optional<Prediction> findForUpdate(Long id);
}
