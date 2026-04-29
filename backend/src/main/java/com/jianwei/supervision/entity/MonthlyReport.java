package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("monthly_report")
public class MonthlyReport {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long driverId;
    private String reportMonth;
    private String reportTitle;
    private String reportSummary;
    private BigDecimal avgSessionScore;
    private Integer totalViolations;
    private String reportJson;
    private String pdfUrl;
    private Integer generateStatus;
    private Integer pushStatus;
    private LocalDateTime generateTime;
    private LocalDateTime pushTime;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
