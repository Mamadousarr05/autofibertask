package com.sonatel.autofibertask.model.dto.request;

@lombok.Data
@lombok.NoArgsConstructor
@lombok.AllArgsConstructor
@lombok.Builder
public  class AvancementUpdateRequest {
    @jakarta.validation.constraints.NotBlank(message = "Le commentaire est obligatoire")
    private String commentaire;

    private String userAction;
}
