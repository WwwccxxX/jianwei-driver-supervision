package com.jianwei.supervision.vo.report;

import lombok.Data;

@Data
public class MonthlyReportVO {
    private Long id;
    private Long driverId;
    private String reportMonth;
    private String reportTitle;
    private String reportSummary;
    private String avgSessionScore;
    private Integer totalViolations;
    private String reportJson;
    private String pdfUrl;
    private Integer generateStatus;
    private Integer pushStatus;
    private String generateTime;
    private String pushTime;
}
