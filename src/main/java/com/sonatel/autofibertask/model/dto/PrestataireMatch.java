package com.sonatel.autofibertask.model.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PrestataireMatch {
    private String nom;
    private String zone;
    private String type; // "quartier" ou "commune"
}
