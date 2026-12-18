package com.jianwei.supervision.vo.report;

import lombok.Data;

@Data
public class MonthlyReportVO {
    private Long id;
    private Long driverId;
    private String driverName;
    private String employeeId;
    private String reportMonth;
    private String reportTitle;
    private String avgSessionScore;
    private Integer totalViolations;
    private String reportMarkdown;
    private String pdfUrl;
    private Integer readStatus;
    private String readTime;
}
