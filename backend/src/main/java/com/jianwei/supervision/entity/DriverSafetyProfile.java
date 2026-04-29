package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("driver_safety_profile")
public class DriverSafetyProfile {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long driverId;
    private Integer profileStatus;
    private BigDecimal profileScore;
    private String riskTagsJson;
    private String trendJson;
    private String summary;
    private LocalDateTime lastCalculatedTime;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
