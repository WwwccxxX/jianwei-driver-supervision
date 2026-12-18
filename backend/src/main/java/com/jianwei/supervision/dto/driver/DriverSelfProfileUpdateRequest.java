package com.jianwei.supervision.dto.driver;

import lombok.Data;

@Data
public class DriverSelfProfileUpdateRequest {
    private String realName;
    private String phone;
    private String email;
    private String address;
}
