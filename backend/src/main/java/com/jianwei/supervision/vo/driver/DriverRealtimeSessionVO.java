package com.jianwei.supervision.vo.driver;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DriverRealtimeSessionVO {
    private String sessionId;
    private Long roomId;
    private String userId;
    private String userSig;
    private Long sdkAppId;
    private String role;
    private String status;
    private String startTime;
    private Long driverId;
    private Long driverUserId;
    private Integer score;
    private String driverName;
    private String vehiclePlate;
    private String note;
    private String currentViolation;
    private String currentViolationLevel;
}
