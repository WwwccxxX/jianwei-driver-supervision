package com.jianwei.supervision.vo.driver;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DriverRealtimeHeartbeatRequest {
    private String sessionId;
    private String networkStatus;
    private Boolean pushing;
}
