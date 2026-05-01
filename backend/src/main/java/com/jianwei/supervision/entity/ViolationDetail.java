package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("violation_detail")
public class ViolationDetail {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long violationId;
    private String violationName;
    private Integer dangerLevel;
    private Integer durationSeconds;
    private String specificBehavior;
    private String evidenceSnapshotUrl;
    private String evidenceVideoUrl;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
