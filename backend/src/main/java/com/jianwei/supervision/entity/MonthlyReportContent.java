package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("monthly_report_content")
public class MonthlyReportContent {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reportId;
    private String reportMarkdown;
    private String pdfUrl;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
