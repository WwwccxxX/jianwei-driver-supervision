package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("fleet_report_content")
public class FleetReportContent {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long fleetReportId;
    private String highlightsJson;
    private String suggestionsJson;
    private String reportMarkdown;
    private String reportJson;
    private String inputSnapshotJson;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
