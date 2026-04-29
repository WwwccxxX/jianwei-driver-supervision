package com.jianwei.supervision.vo.auth;

import lombok.Data;

@Data
public class AdminApplyListItemVO {
    private Long id;
    private String email;
    private String username;
    private String purpose;
    private Integer applyStatus;
    private String reviewReason;
    private String createTime;
}
