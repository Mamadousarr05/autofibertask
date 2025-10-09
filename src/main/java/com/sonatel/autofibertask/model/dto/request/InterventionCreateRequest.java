package com.sonatel.autofibertask.model.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;



// ===== REQUEST DTOs =====

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterventionCreateRequest {

    @NotBlank(message = "NDEM est obligatoire")
    @Size(max = 50)
    private String ndem;

    private String etat;
    private String zone;
    private String intervenant;
    private String tache;
    private String adresseInst;
    private String commandeClient;
    private String newNd;
    private String contactMobile;
    private String commentaire1Rotl;
    private String motifCommentRotl;
}

