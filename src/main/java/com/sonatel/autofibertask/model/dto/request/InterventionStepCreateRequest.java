package com.sonatel.autofibertask.model.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterventionStepCreateRequest {

    @NotBlank(message = "Le statut est obligatoire")
    private String statusStep;

    private String commentairrotl1;

    private String motifcommentairrotl;

    private String pretataire;

    private String tache;

    private String userAction;

    private Boolean solder;

    // ID de l'intervention parente (classique)
    private Long interventionId;

    // ID de l'intervention 5G parente
//    private String interventions5GId;
}
