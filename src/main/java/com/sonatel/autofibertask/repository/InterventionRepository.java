package com.sonatel.autofibertask.repository;

import com.sonatel.autofibertask.model.Intervention;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface InterventionRepository extends JpaRepository<Intervention, Long>,
        JpaSpecificationExecutor<Intervention> {

    // Recherche par NDEM
    Optional<Intervention> findByNdem(String ndem);

    boolean existsByNdem(String ndem);

    // Recherche par statut
    List<Intervention> findByStatus(String status);

    List<Intervention> findByStatusIn(List<String> statuses);

    List<Intervention> findByStatusNot(String status);

    // Recherche par intervenant
    List<Intervention> findByIntervenant(String intervenant);

    List<Intervention> findByIntervenantIgnoreCase(String intervenant);

    Page<Intervention> findByIntervenantNotIn(List<String> intervenants, Pageable pageable);

    // Recherche par zone
    List<Intervention> findByZone(String zone);

    @Modifying
    @Query("UPDATE Intervention i SET i.zone = :nouvelleZone, i.zoneUppercase = :nouvelleZone " +
            "WHERE i.zone = :ancienneZone")
    int updateZone(@Param("ancienneZone") String ancienneZone,
                   @Param("nouvelleZone") String nouvelleZone);

    // Recherche par date
    List<Intervention> findByCreationDateBetween(LocalDateTime start, LocalDateTime end);

    @Query("SELECT i FROM Intervention i WHERE DATE(i.creationDate) = :date")
    List<Intervention> findByCreationDateOnly(@Param("date") LocalDateTime date);

    // Interventions du jour
    @Query("SELECT i FROM Intervention i WHERE " +
            "i.creationDate >= :today AND i.creationDate < :tomorrow " +
            "AND i.intervenant NOT IN :excludedIntervenants " +
            "AND i.status != 'MSV' " +
            "ORDER BY i.actionDateEdf DESC")
    List<Intervention> findTodayInterventions(
            @Param("today") LocalDateTime today,
            @Param("tomorrow") LocalDateTime tomorrow,
            @Param("excludedIntervenants") List<String> excludedIntervenants
    );

    // Interventions programmables du jour
    @Query("SELECT i FROM Intervention i WHERE " +
            "i.creationDate >= :today AND i.creationDate < :tomorrow " +
            "AND i.intervenant NOT IN ('', 'Prestataire suivant le Zoning') " +
            "AND i.status != 'MSV' " +
            "ORDER BY i.actionDateEdf DESC")
    List<Intervention> findTodayProgrammableInterventions(
            @Param("today") LocalDateTime today,
            @Param("tomorrow") LocalDateTime tomorrow
    );

    // Interventions avec status vide ou null
    @Query("SELECT i FROM Intervention i WHERE i.status IS NULL OR i.status = '' OR i.status = 'VA'")
    List<Intervention> findInterventionsWithEmptyOrVAStatus();

    // Recherche pour panier
    @Query("SELECT i FROM Intervention i WHERE " +
            "i.status IN ('BLQ', 'RST') " +
            "AND i.intervenant NOT IN ('', 'Prestataire suivant le Zoning') " +
            "AND i.statusCap = 'En attente'")
    List<Intervention> findPanierInterventions();

    // Interventions par marché
    @Query("SELECT i FROM Intervention i WHERE " +
            "i.commandeClient IN :commandes " +
            "AND i.creationDate >= :today AND i.creationDate < :tomorrow " +
            "AND i.intervenant NOT IN ('', 'Prestataire suivant le Zoning') " +
            "AND i.status != 'MSV' " +
            "ORDER BY i.actionDateEdf DESC")
    List<Intervention> findByMarcheAndToday(
            @Param("commandes") List<String> commandes,
            @Param("today") LocalDateTime today,
            @Param("tomorrow") LocalDateTime tomorrow
    );

    // Interventions payées
    @Query("SELECT i FROM Intervention i LEFT JOIN FETCH i.interventionSteps " +
            "WHERE i.status IN ('MSV', 'SRIT', 'RIT', 'SUR') " +
            "ORDER BY i.actionDateEdf DESC")
    List<Intervention> findPayedInterventions();

    // Statistiques
    @Query("SELECT i.intervenant, COUNT(i) FROM Intervention i WHERE " +
            "i.creationDate >= :today AND i.creationDate < :tomorrow " +
            "AND i.intervenant NOT IN ('', 'Prestataire suivant le Zoning') " +
            "AND i.status != 'MSV' " +
            "GROUP BY i.intervenant")
    List<Object[]> findStatsGroupByIntervenant(
            @Param("today") LocalDateTime today,
            @Param("tomorrow") LocalDateTime tomorrow
    );

    // Mise à jour en masse
    @Modifying
    @Query("UPDATE Intervention i SET i.status = :status WHERE i.id IN :ids")
    int bulkUpdateStatus(@Param("ids") List<String> ids, @Param("status") String status);

    @Modifying
    @Query("UPDATE Intervention i SET i.creationDate = :newDate WHERE i.status != 'MSV' " +
            "AND i.intervenant NOT IN ('', 'CAP', 'Prestataire suivant le Zoning')")
    int updateAllCreationDates(@Param("newDate") LocalDateTime newDate);

    @Modifying
    @Query("UPDATE Intervention i SET i.intervenant = :nouvelIntervenant WHERE i.zone = :zone")
    int updateIntervenantByZone(@Param("zone") String zone,
                                @Param("nouvelIntervenant") String nouvelIntervenant);

    // Suppression
    @Modifying
    @Query("DELETE FROM Intervention i WHERE i.intervenant = :intervenant AND i.status != 'PEST'")
    int deleteByIntervenantExceptPest(@Param("intervenant") String intervenant);

    @Modifying
    @Query("DELETE FROM Intervention i WHERE " +
            "i.actionDateEdf >= :startDate AND i.actionDateEdf < :endDate")
    int deleteByActionDateRange(@Param("startDate") LocalDateTime startDate,
                                @Param("endDate") LocalDateTime endDate);

    // Recherche complexe avec pagination
    @Query("SELECT i FROM Intervention i WHERE " +
            "(:ndem IS NULL OR i.ndem LIKE %:ndem%) AND " +
            "(:intervenant IS NULL OR i.intervenant LIKE %:intervenant%) AND " +
            "(:zone IS NULL OR i.zone LIKE %:zone%) AND " +
            "(:status IS NULL OR i.status = :status)")
    Page<Intervention> searchInterventions(
            @Param("ndem") String ndem,
            @Param("intervenant") String intervenant,
            @Param("zone") String zone,
            @Param("status") String status,
            Pageable pageable
    );

    // Compter les interventions
    long countByStatus(String status);

    long countByIntervenant(String intervenant);

    @Query("SELECT COUNT(i) FROM Intervention i WHERE " +
            "i.creationDate >= :today AND i.creationDate < :tomorrow")
    long countTodayInterventions(@Param("today") LocalDateTime today,
                                 @Param("tomorrow") LocalDateTime tomorrow);
    @Query("SELECT i FROM Intervention i WHERE i.status IS NULL OR i.status = ''")
    List<Intervention> findWithEmptyOrNullStatus();

}