package com.sonatel.autofibertask.model.dto;

import lombok.Data;

import java.util.List;

@Data
public class PrestataireDto {
    private String nom;
    private List<String> quartiers;
    private List<String> communes;
}