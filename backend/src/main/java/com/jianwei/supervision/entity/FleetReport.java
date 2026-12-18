package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("fleet_report")
public class FleetReport {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long adminUserId;
    private LocalDateTime reportDate;
    private Integer reportYear;
    private Integer reportMonth;
    private Integer reportDay;
    private String rangeType;
    private String modelName;
    private String reportTitle;
    private String riskLevel;
    private BigDecimal reportScore;
    private Integer totalDrivers;
    private Integer totalViolations;
    private String reportMarkdown;
    private String pdfUrl;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
