package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("driving_session")
public class DrivingSession {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long driverId;
    private Long vehicleId;
    private Integer streamOnlineStatus;
    private Integer inferenceStatus;
    private LocalDateTime lastStreamHeartbeatTime;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer durationSeconds;
    private BigDecimal sessionScore;
    private Integer violationCount;
    private Long roomId;
    private String vodFileId;
    @TableField(exist = false)
    private String playbackUrl;
    private Integer recordingStatus;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
