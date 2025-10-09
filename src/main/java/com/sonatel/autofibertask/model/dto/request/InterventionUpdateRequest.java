package com.sonatel.autofibertask.model.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterventionUpdateRequest {

    private String intervenant;
    private String zone;
    private String status;
    private String statusCap;
    private String commentaireCap;
    private String userAction;
    private String tache;
}
