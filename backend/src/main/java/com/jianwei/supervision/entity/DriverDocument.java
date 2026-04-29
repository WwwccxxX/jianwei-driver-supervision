package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("driver_document")
public class DriverDocument {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long driverId;
    private String docType;
    private String docName;
    private String fileUrl;
    private Integer uploadStatus;
    private LocalDateTime uploadTime;
    private LocalDate expireDate;
    private String remark;
    private Integer deleted;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
