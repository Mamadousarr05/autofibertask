package com.sonatel.autofibertask.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SyncResultDto {

    private boolean success;
    private int updatedCount;
    private int vaRecupere;
    private int vaAffectees;
    private int statusDifferentCount;
    private List<Long> updatedIds;
//    private List<IgnoredDemand> ignoredDemands;
}

