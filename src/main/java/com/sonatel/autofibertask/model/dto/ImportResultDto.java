package com.sonatel.autofibertask.model.dto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ImportResultDto {

    private int imported;
    private int skipped;
    private int errors;
    private String message;
}
