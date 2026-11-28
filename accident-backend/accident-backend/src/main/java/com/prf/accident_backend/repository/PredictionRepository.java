package com.prf.accident_backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.prf.accident_backend.entity.Prediction;

public interface PredictionRepository
        extends JpaRepository<Prediction, Long> {

    List<Prediction> findByUser_IdOrderByCreatedAtDesc(Long userId);

    List<Prediction> findAllByOrderByCreatedAtDesc();
}