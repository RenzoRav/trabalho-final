package com.prf.accident_backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import com.prf.accident_backend.entity.Analysis;

import jakarta.persistence.LockModeType;

public interface AnalysisRepository extends JpaRepository<Analysis, Long> {
    List<Analysis> findByDeletedAtIsNullOrderByIdDesc();

    List<Analysis> findByUser_IdAndDeletedAtIsNullOrderByIdDesc(Long userId);

    Optional<Analysis> findByIdAndDeletedAtIsNull(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select analysis from Analysis analysis where analysis.id = :id and analysis.deletedAt is null")
    Optional<Analysis> findActiveForUpdate(Long id);
}
