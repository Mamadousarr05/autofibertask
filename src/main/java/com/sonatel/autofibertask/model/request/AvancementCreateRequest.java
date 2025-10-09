package com.sonatel.autofibertask.model.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AvancementCreateRequest {

    @NotBlank(message = "Le commentaire est obligatoire")
    private String commentaire;

    private String userAction;

    // ⚠️ Attention: @NotBlank n'est pas adapté pour un Long → utiliser @NotNull
    @jakarta.validation.constraints.NotNull(message = "L'ID de l'intervention est obligatoire")
    private Long interventionId;

    @jakarta.validation.constraints.NotNull(message = "L'ID du step est obligatoire")
    private Long interventionStepId;
}
