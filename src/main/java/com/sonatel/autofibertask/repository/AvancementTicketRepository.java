package com.sonatel.autofibertask.repository;


import com.sonatel.autofibertask.model.AvancementTicket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AvancementTicketRepository extends JpaRepository<AvancementTicket, Long> {

    // Recherche par intervention step
    List<AvancementTicket> findByInterventionStepId(String interventionStepId);

    // Recherche par intervention
    List<AvancementTicket> findByInterventionId(String interventionId);

    // Recherche par date
    List<AvancementTicket> findByDateBetween(LocalDateTime start, LocalDateTime end);

    // Supprimer par intervention step
    void deleteByInterventionStepId(String interventionStepId);

    // Supprimer par intervention
    void deleteByInterventionId(String interventionId);
}
