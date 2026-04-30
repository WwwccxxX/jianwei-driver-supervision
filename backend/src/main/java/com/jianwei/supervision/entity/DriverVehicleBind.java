package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("driver_vehicle_bind")
public class DriverVehicleBind {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long driverId;
    private Long vehicleId;
    private LocalDateTime bindStartTime;
    private LocalDateTime bindEndTime;
    private Integer isCurrent;
    private Integer deleted;
}
