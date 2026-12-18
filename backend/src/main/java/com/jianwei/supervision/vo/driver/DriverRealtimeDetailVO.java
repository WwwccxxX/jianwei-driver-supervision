package com.jianwei.supervision.vo.driver;

import lombok.Data;

import java.util.List;

@Data
public class DriverRealtimeDetailVO {
    private DriverRealtimeSessionVO session;
    private Integer safetyScore;
    private String currentStatus;
    private String currentAlertType;
    private String currentAlertText;
    private List<DriverRealtimeEventVO> recentEvents;
}
