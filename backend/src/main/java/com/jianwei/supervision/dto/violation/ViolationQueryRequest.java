package com.jianwei.supervision.dto.violation;

import lombok.Data;

@Data
public class ViolationQueryRequest {
    private String keyword;
    private String type;
    private String level;
    private String date;
    private String scope;
    private Long page = 1L;
    private Long pageSize = 8L;
}
