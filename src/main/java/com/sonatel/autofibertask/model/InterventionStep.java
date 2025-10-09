package com.sonatel.autofibertask.model;


import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * Modèle InterventionStep
 * Représente une étape dans le cycle de vie d'une intervention
 * Peut être liée soit à une Intervention classique, soit à une Intervention5G
 */
@Entity
@Table(name = "intervention_steps", indexes = {
        @Index(name = "idx_intervention_id", columnList = "intervention_id"),
        @Index(name = "idx_action_date", columnList = "action_date"),
        @Index(name = "idx_status_step", columnList = "status_step"),
        @Index(name = "idx_pretataire", columnList = "pretataire"),
        @Index(name = "idx_tache", columnList = "tache")
})
@EntityListeners(AuditingEntityListener.class)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterventionStep {

    /**
     * Identifiant unique généré automatiquement
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", length = 36)
    private Long id;

    /**
     * Commentaire ROTL 1
     * Correspond au champ commentaire de l'intervention
     */
    @Column(name = "commentairrotl1", length = 1000)
    private String commentairrotl1;

    /**
     * Action effectuée par l'utilisateur
     */
    @Column(name = "user_action", length = 255)
    private String userAction;

    /**
     * Motif du commentaire ROTL
     */
    @Column(name = "motifcommentairrotl", length = 500)
    private String motifcommentairrotl;

    /**
     * Date de l'action/étape
     * Générée automatiquement à la création
     */
    @CreatedDate
    @Column(name = "action_date", nullable = false, updatable = false)
    private LocalDateTime actionDate;

    /**
     * Statut de l'étape (obligatoire)
     * Exemples: VA, TIA, MSV, BLQ, RST, PEST, etc.
     */
    @Column(name = "status_step", nullable = false, length = 50)
    private String statusStep;

    /**
     * Nom du prestataire
     */
    @Column(name = "pretataire", length = 255)
    private String pretataire;

    /**
     * Indique si l'étape est soldée
     */
    @Column(name = "solder")
    private Boolean solder;

    /**
     * Tâche associée à l'étape
     * Exemples: Installation, Survey, Déploiement, etc.
     */
    @Column(name = "tache", length = 255)
    private String tache;

    // ========================================
    // RELATIONS
    // ========================================

    /**
     * Relation ManyToOne avec Intervention
     * Une étape appartient à UNE intervention classique
     * @JsonBackReference évite la sérialisation circulaire
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "intervention_id", foreignKey = @ForeignKey(name = "fk_step_intervention"))
    @JsonBackReference("intervention-steps")
    private Intervention intervention;

    /**
     * Relation ManyToOne avec Interventions5G
     * Une étape peut aussi appartenir à UNE intervention 5G
     * @JsonBackReference évite la sérialisation circulaire
     */
//    @ManyToOne(fetch = FetchType.LAZY)
//    @JoinColumn(name = "interventions5g_id", foreignKey = @ForeignKey(name = "fk_step_intervention5g"))
//    @JsonBackReference("intervention5g-steps")
//    private Interventions5G interventions5G;

    // ========================================
    // LIFECYCLE CALLBACKS
    // ========================================

    /**
     * Initialise la date d'action avant la création
     */
    @PrePersist
    public void prePersist() {
        if (this.actionDate == null) {
            this.actionDate = LocalDateTime.now();
        }
    }

    // ========================================
    // MÉTHODES UTILITAIRES
    // ========================================

    /**
     * Vérifie si l'étape est liée à une intervention classique
     */
    public boolean hasIntervention() {
        return this.intervention != null;
    }

    /**
     * Vérifie si l'étape est liée à une intervention 5G
     */
//    public boolean hasIntervention5G() {
//        return this.interventions5G != null;
//    }

    /**
     * Récupère l'ID de l'intervention parente (classique ou 5G)
     */
//    public String getParentInterventionId() {
//        if (hasIntervention()) {
//            return this.intervention.getId();
//        } else if (hasIntervention5G()) {
//            return this.interventions5G.getId();
//        }
//        return null;
//    }

    /**
     * Définit la relation avec une intervention classique
     */
//    public void setInterventionRelation(Intervention intervention) {
//        this.intervention = intervention;
//        this.interventions5G = null; // Une étape ne peut être liée qu'à un seul type
//    }

    /**
     * Définit la relation avec une intervention 5G
     */
//    public void setIntervention5GRelation(Interventions5G interventions5G) {
//        this.interventions5G = interventions5G;
//        this.intervention = null; // Une étape ne peut être liée qu'à un seul type
//    }

    /**
     * Vérifie si l'étape est soldée
     */
    public boolean isSoldered() {
        return Boolean.TRUE.equals(this.solder);
    }

    /**
     * Override toString pour éviter les références circulaires
     */
    @Override
    public String toString() {
        return "InterventionStep{" +
                "id='" + id + '\'' +
                ", statusStep='" + statusStep + '\'' +
                ", actionDate=" + actionDate +
                ", tache='" + tache + '\'' +
                ", pretataire='" + pretataire + '\'' +
                ", solder=" + solder +
                '}';
    }
}

