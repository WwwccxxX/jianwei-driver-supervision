package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("driving_session")
public class DrivingSession {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long driverId;
    private Long vehicleId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer durationSeconds;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
