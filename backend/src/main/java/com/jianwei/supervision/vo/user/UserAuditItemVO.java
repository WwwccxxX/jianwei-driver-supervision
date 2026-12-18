package com.jianwei.supervision.vo.user;

import lombok.Data;

@Data
public class UserAuditItemVO {
    private Long id;
    private String code;
    private String name;
    private String email;
    private String phone;
    private String type;
    private String status;
    private String region;
    private String company;
    private Integer points;
    private String lastActive;
    private String joinDate;
    private Boolean isOnline;
}
