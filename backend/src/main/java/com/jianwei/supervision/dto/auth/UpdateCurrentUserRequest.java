package com.jianwei.supervision.dto.auth;

import lombok.Data;

@Data
public class UpdateCurrentUserRequest {
    private String realName;
    private String email;
    private String phone;
    private String avatarUrl;
}
