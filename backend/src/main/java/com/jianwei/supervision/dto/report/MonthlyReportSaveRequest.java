package com.jianwei.supervision.dto.report;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class MonthlyReportSaveRequest {
    @NotNull(message = "驾驶员ID不能为空")
    private Long driverId;
    @NotBlank(message = "报告月份不能为空")
    private String reportMonth;
    @NotBlank(message = "报告标题不能为空")
    private String reportTitle;
    private String reportSummary;
    private String avgSessionScore;
    private Integer totalViolations;
    private String reportJson;
    private String pdfUrl;
    private Integer generateStatus;
    private Integer pushStatus;
}
