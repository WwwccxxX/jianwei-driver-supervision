package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("driver_profile")
public class DriverProfile {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long createdBy;
    private String employeeId;
    private String idCardNo;
    private String licenseNo;
    private String licenseType;
    private Integer gender;
    private LocalDate birthDate;
    private String address;
    private LocalDate hireDate;
    private String photoUrl;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
