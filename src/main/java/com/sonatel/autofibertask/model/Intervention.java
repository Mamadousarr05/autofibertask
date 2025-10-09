package com.sonatel.autofibertask.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "interventions", indexes = {
        @Index(name = "idx_ndem", columnList = "ndem"),
        @Index(name = "idx_status", columnList = "status"),
        @Index(name = "idx_intervenant", columnList = "intervenant"),
        @Index(name = "idx_creation_date", columnList = "creation_date"),
        @Index(name = "idx_zone", columnList = "zone")
})
@EntityListeners(AuditingEntityListener.class)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Intervention {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Attributs Elasticsearch/ROTL
    @Column(name = "ndem", unique = true, nullable = false, length = 50)
    private String ndem;

    @Column(name = "etat", length = 50)
    private String etat;

    @Column(name = "zone", length = 100)
    private String zone;

    @Column(name = "zone_uppercase", length = 100)
    private String zoneUppercase; // Correspond à ZONE en majuscules

    @Column(name = "prestataire", length = 255)
    private String prestataire;

    @Column(name = "sens", length = 50)
    private String sens;

    @Column(name = "commentaire_rotl", length = 1000)
    private String commentaireRotl;

    @Column(name = "marche", length = 100)
    private String marche;

    @Column(name = "libelle_commentaire", length = 1000)
    private String libelleCommentaire;

    @Column(name = "contact_mobile", length = 50)
    private String contactMobile;

    @Column(name = "commande_client", length = 50)
    private String commandeClient;

    @Column(name = "coper", length = 50)
    private String coper;

    @Column(name = "type_article", length = 50)
    private String typeArticle;

    @Column(name = "intervenant", length = 255)
    private String intervenant;

    @Column(name = "tache", length = 255)
    private String tache;

    @Column(name = "new_nd", length = 20)
    private String newNd;

    @Column(name = "adresse_inst", length = 2000)
    private String adresseInst;

    @Column(name = "motif_comment_rotl", length = 500)
    private String motifCommentRotl;

    @Column(name = "action_intervention", length = 255)
    private String actionIntervention;

    @Column(name = "date_kro", length = 50)
    private String dateKro;

    @Column(name = "commentaire1_rotl", length = 2000)
    private String commentaire1Rotl;

    @Column(name = "date_val", length = 50)
    private String dateVal;

    @Column(name = "segment", length = 50)
    private String segment;

    @Column(name = "nom", length = 255)
    private String nom;

    @Column(name = "viacc", length = 100)
    private String viacc;

    @Column(name = "date_enr", length = 50)
    private String dateEnr;

    @Column(name = "login_enr", length = 100)
    private String loginEnr;

    // Attributs Senpilpro
    @Column(name = "status", length = 50)
    private String status;

    @Column(name = "status_cap", length = 50)
    private String statusCap;

    @Column(name = "phone_number", length = 20)
    private String phoneNumber;

    @Column(name = "name_client", length = 255)
    private String nameClient;

    @Column(name = "contact_number", length = 20)
    private String contactNumber;

    @Column(name = "offer", length = 100)
    private String offer;

    @Column(name = "customer_address", length = 2000)
    private String customerAddress;

    @Column(name = "customer_latitude", length = 50)
    private String customerLatitude;

    @Column(name = "customer_longitude", length = 50)
    private String customerLongitude;

    @Column(name = "numero_demande", length = 50)
    private String numeroDemande;

    @Column(name = "subcontract_team_name", length = 255)
    private String subcontractTeamName;

    @Column(name = "technician_name", length = 255)
    private String technicianName;

    @Column(name = "tache_technicien", length = 255)
    private String tacheTechnicien;

    @Column(name = "date_intervention", length = 50)
    private String dateIntervention;

    @Column(name = "date_rdv", length = 50)
    private String dateRdv;

    @Column(name = "message_go_pov", length = 1000)
    private String messageGoPov;

    @Column(name = "status_message", length = 500)
    private String statusMessage;

    @Column(name = "etat_validation")
    private Boolean etatValidation;

    @Column(name = "paye")
    private Boolean paye;

    // Champs de gestion interne
    @Column(name = "user_id", length = 100)
    private String userId;

    @Column(name = "commentaire_cap", length = 1000)
    private String commentaireCap;

    @Column(name = "user_action", length = 255)
    private String userAction;
    @Column(name = "tentatives_affectation")
    private Integer tentativesAffectation = 0;

    // Dates
    @CreatedDate
    @Column(name = "creation_date", nullable = false, updatable = false)
    private LocalDateTime creationDate;

    @LastModifiedDate
    @Column(name = "action_date_edf")
    private LocalDateTime actionDateEdf;

//    // Relations
    @OneToMany(mappedBy = "intervention", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<InterventionStep> interventionSteps = new ArrayList<>();

    // Méthodes utilitaires
    public void addInterventionStep(InterventionStep step) {
        interventionSteps.add(step);
        step.setIntervention(this);
    }

    public void removeInterventionStep(InterventionStep step) {
        interventionSteps.remove(step);
        step.setIntervention(null);
    }

    @PrePersist
    public void prePersist() {
        if (this.creationDate == null) {
            this.creationDate = LocalDateTime.now();


        }
    }



    @PreUpdate
    public void preUpdate() {
        this.actionDateEdf = LocalDateTime.now();
    }

    @Enumerated(EnumType.STRING)
    @Column(name = "evolution_demande")
    private EvolutionDemande evolutionDemande;
}