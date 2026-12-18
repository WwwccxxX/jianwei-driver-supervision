package com.jianwei.supervision.dto.driver;

import lombok.Data;

@Data
public class DriverRealtimeHeartbeatRequest {
    private String sessionId;
    private String networkStatus;
    private Boolean pushing;
}
