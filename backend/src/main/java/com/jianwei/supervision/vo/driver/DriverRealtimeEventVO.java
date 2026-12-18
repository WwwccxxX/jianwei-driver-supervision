package com.jianwei.supervision.vo.driver;

import lombok.Data;

@Data
public class DriverRealtimeEventVO {
    private Long violationId;
    private String label;
    private String eventCode;
    private String level;
    private Integer confidence;
    private String time;
    private Integer durationSeconds;
    private String description;
}
