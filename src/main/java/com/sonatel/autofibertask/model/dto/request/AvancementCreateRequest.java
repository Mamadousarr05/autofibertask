package com.sonatel.autofibertask.model.dto.request;

@lombok.Data
@lombok.NoArgsConstructor
@lombok.AllArgsConstructor
@lombok.Builder
public  class AvancementCreateRequest {
    @jakarta.validation.constraints.NotBlank(message = "Le commentaire est obligatoire")
    private String commentaire;

    private String userAction;

    @jakarta.validation.constraints.NotBlank(message = "L'ID de l'intervention est obligatoire")
    private Long interventionId;

    @jakarta.validation.constraints.NotBlank(message = "L'ID du step est obligatoire")
    private Long interventionStepId;
}
