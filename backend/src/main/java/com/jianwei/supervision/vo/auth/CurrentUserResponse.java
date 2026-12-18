package com.jianwei.supervision.vo.auth;

import lombok.Data;

@Data
public class CurrentUserResponse {
    private Long id;
    private String username;
    private String realName;
    private String email;
    private String phone;
    private Integer role;
    private String avatarUrl;
    private Boolean isOnline;
}
