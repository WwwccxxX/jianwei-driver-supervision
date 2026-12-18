package com.jianwei.supervision.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AlgorithmEventIngestRequest {
    @NotBlank(message = "sessionId不能为空")
    private String sessionId;
    @NotBlank(message = "eventCode不能为空")
    private String eventCode;
    private String rawDetection;
    private Integer emotionLabel;
    private String startTime;
    private String endTime;
    private Integer durationSeconds;
    @Min(0)
    @Max(100)
    private Integer confidence;
    @Min(1)
    @Max(4)
    private Integer dangerLevel;
    private String remark;
    @NotNull(message = "timestamp不能为空")
    private Long timestamp;
}
