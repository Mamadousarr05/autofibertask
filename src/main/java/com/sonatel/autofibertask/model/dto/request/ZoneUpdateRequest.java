package com.sonatel.autofibertask.model.dto.request;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;


@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ZoneUpdateRequest {

    @NotBlank
    private String ancienneZone;

    @NotBlank
    private String nouvelleZone;
}
