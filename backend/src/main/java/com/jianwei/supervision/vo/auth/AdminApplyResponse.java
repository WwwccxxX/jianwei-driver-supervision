package com.jianwei.supervision.vo.auth;

import lombok.Data;

@Data
public class AdminApplyResponse {

    private Long applyId;

    private String status;

    private String message;

    private String suggestedUsername;
}
