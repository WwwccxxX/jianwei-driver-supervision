package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("monitor_stream")
public class MonitorStream {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long driverId;
    private Long vehicleId;
    private String streamName;
    private String streamUrl;
    private String streamProtocol;
    private Integer isOnline;
    private LocalDateTime lastHeartbeatTime;
    private Integer deleted;
}
