package com.sonatel.autofibertask.model.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InterventionResponse {

    private Long id;
    private String ndem;
    private String etat;
    private String zone;
    private String intervenant;
    private String tache;
    private String status;
    private String statusCap;
    private String newNd;
    private String contactMobile;
    private String nameClient;
    private String adresseInst;
    private String commandeClient;
    private String commentaire1Rotl;
    private String motifCommentRotl;
    private String subcontractTeamName;
    private String technicianName;
    private LocalDateTime creationDate;
    private LocalDateTime actionDateEdf;
    private List<InterventionStepDto> interventionSteps;
}
