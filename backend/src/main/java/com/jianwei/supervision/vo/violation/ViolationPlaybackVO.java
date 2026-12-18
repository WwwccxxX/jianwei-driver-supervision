package com.jianwei.supervision.vo.violation;

import lombok.Data;

@Data
public class ViolationPlaybackVO {
    private Long violationId;
    private Long sessionId;
    private String tripId;
    private String videoUrl;
    private String videoStartTime;
    private String videoEndTime;
    private Integer videoDurationSeconds;
    private String violationStartTime;
    private String violationEndTime;
    private Integer clipStartOffsetSeconds;
    private Integer clipEndOffsetSeconds;
    private Integer clipDurationSeconds;
}
