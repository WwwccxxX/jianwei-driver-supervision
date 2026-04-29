package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("vehicle_info")
public class VehicleInfo {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String plateNo;
    private String vehicleType;
    private String brandModel;
    private String deviceSn;
    private String cameraChannelNo;
    private Integer status;
    private Integer deleted;
}
