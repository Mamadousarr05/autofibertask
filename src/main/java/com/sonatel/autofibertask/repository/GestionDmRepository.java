package com.sonatel.autofibertask.repository;


import com.sonatel.autofibertask.model.GestionDm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GestionDmRepository extends JpaRepository<GestionDm, Long> {

    // Recherche par type
    @Query("SELECT g FROM GestionDm g JOIN g.types t WHERE t = :type")
    List<GestionDm> findByType(@Param("type") String type);

    // Recherche par commentaire
    List<GestionDm> findByCommentaireContainingIgnoreCase(String commentaire);

    // Recherche par motif
    List<GestionDm> findByMotifContainingIgnoreCase(String motif);

    // Recherche par tâche
    List<GestionDm> findByTache(String tache);
}
