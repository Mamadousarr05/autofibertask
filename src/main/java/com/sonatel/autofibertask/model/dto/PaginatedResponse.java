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
public class PaginatedResponse<T> {

    private List<T> data;
    private long recordsTotal;
    private long recordsFiltered;
    private int currentPage;
    private int pageSize;
}
