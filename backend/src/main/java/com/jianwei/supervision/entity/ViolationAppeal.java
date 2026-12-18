package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("violation_appeal")
public class ViolationAppeal {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long violationId;
    private Long driverId;
    private String appealReason;
    private Integer appealStatus;
    private Long reviewBy;
    private LocalDateTime reviewTime;
    private String reviewNote;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
