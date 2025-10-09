package com.sonatel.autofibertask.model.dto.request;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@NoArgsConstructor
@AllArgsConstructor
@Builder
@Data
public class BulkUpdateRequest {

    private List<Long> interventionIds;
    private String intervenant;
    private String zone;
    private String status;
    private String commentaireCap;
    private String userAction;
}
