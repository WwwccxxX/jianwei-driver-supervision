package com.jianwei.supervision.vo.settings;

import lombok.Data;

@Data
public class SystemSettingsVO {
    private String name;
    private String role;
    private String id;
    private String email;
    private String phone;
    private String joinDate;
    private String enterprise;
    private String lastLogin;
    private String avatar;
    private ThresholdConfigVO thresholds;
}
