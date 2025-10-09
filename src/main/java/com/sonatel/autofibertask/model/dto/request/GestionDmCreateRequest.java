package com.sonatel.autofibertask.model.dto.request;

import java.util.List;

@lombok.Data
@lombok.NoArgsConstructor
@lombok.AllArgsConstructor
@lombok.Builder
public  class GestionDmCreateRequest {
    private String commentaire;

    @jakarta.validation.constraints.NotBlank(message = "Le motif est obligatoire")
    private String motif;

    private String tache;

    @jakarta.validation.constraints.NotEmpty(message = "Au moins un type est requis")
    @jakarta.validation.constraints.Size(min = 1, message = "Au moins un type est requis")
    private List<String> types; // CAP, PPGP, PPOE, PRESTATAIRE
}

