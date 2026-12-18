package com.jianwei.supervision.dto.ai;

import lombok.Data;

@Data
public class NormalizedInferenceEvent {
    private String eventCode;
    private String category;
    private String level;
    private Integer dangerLevel;
    private Integer confidence;
    private String rawType;
    private String rawLabel;
    private String remark;
}
