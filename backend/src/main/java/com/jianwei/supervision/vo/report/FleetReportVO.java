package com.jianwei.supervision.vo.report;

import lombok.Data;

@Data
public class FleetReportVO {
    private Long id;
    private Long adminUserId;
    private String reportDate;
    private String rangeType;
    private String modelName;
    private String reportTitle;
    private String riskLevel;
    private String reportScore;
    private Integer totalDrivers;
    private Integer totalViolations;
    private String reportMarkdown;
    private String pdfUrl;
}
