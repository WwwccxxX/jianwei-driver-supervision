package com.jianwei.supervision.dto.user;

import lombok.Data;

@Data
public class UserAuditQueryRequest {
    private String keyword;
    private String company;
    private String role;
    private String status;
    private Long page = 1L;
    private Long pageSize = 10L;
}
