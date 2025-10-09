package com.sonatel.autofibertask.repository;



import com.sonatel.autofibertask.model.Commande;
import com.sonatel.autofibertask.model.CommandeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CommandeRepository extends JpaRepository<Commande, Long> {

    // Recherche par nom
    Optional<Commande> findByName(String name);

    // Recherche par type
    List<Commande> findByType(CommandeType type);

    // Vérifier l'existence
    boolean existsByName(String name);
}
