package com.sonatel.autofibertask.model.dto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StatsResponse {

    private String intervenant;
    private long count;
    private long installations;
    private long nonInstallations;
    private long installationsDemarree;
    private long installationsNonDemarree;
    private double pourcentageInstallations;
    private double pourcentageNonInstallations;
    private double pourcentageInstallationsDemarree;
    private double pourcentageInstallationsNonDemarree;
}
