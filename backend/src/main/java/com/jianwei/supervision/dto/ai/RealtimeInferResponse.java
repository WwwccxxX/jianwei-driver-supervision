package com.jianwei.supervision.dto.ai;

import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class RealtimeInferResponse {
    private Boolean success;
    private Map<String, Object> data;

    @Data
    public static class DetectionItem {
        private String className;
        private Double confidence;
        private Double x1;
        private Double y1;
        private Double x2;
        private Double y2;
        private Double durationSec;
    }

    @Data
    public static class ViolationSummary {
        private String overallLevel;
        private Integer severeCount;
        private Integer mildCount;
    }

    @Data
    public static class ViolationItem {
        private String type;
        private String level;
        private String status;
    }
}
