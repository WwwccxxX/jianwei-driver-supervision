package com.jianwei.supervision.dto.driver;

import lombok.Data;

@Data
public class DriverQueryRequest {
    private String keyword;
    private String licenseType;
    private String status;
    private Long page = 1L;
    private Long pageSize = 10L;
}
