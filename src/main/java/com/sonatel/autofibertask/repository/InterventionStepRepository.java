package com.sonatel.autofibertask.repository;

import com.sonatel.autofibertask.model.InterventionStep;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface InterventionStepRepository extends JpaRepository<InterventionStep, Long> {

    // Recherche par intervention
    List<InterventionStep> findByInterventionId(String interventionId);

    // Recherche par intervention avec tri
    List<InterventionStep> findByInterventionIdOrderByActionDateDesc(Long interventionId);

    // Recherche par statut
    List<InterventionStep> findByStatusStep(String statusStep);

    // Recherche par date
    List<InterventionStep> findByActionDateBetween(LocalDateTime start, LocalDateTime end);

    // Dernier step d'une intervention
    @Query("SELECT s FROM InterventionStep s WHERE s.intervention.id = :interventionId " +
            "ORDER BY s.actionDate DESC")
    List<InterventionStep> findLastStepByInterventionId(@Param("interventionId") String interventionId);

    // Compter les steps par intervention
    long countByInterventionId(String interventionId);

    // Supprimer par intervention
    void deleteByInterventionId(Long interventionId);
}
