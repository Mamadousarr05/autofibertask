package com.sonatel.autofibertask.model.dto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SenpilproInterventionDto {

    private String subcontractTeamName;
    private String dateLimiteIntervention;
    private String legacyId;
    private String type;
    private String zone;
    private String tacheTechnicien;
}
