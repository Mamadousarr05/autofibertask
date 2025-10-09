package com.sonatel.autofibertask.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


// ===== GestionDm.java =====
@Entity
@Table(name = "gestion_dm")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GestionDm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "commentaire", length = 1000)
    private String commentaire;

    @Column(name = "tache", length = 255)
    private String tache;

    @Column(name = "motif", length = 500)
    private String motif;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "gestion_dm_types", joinColumns = @JoinColumn(name = "gestion_dm_id"))
    @Column(name = "type")
    private java.util.List<String> types; // CAP, PPGP, PPOE, PRESTATAIRE
}
