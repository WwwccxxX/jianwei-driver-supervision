package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("admin_register_apply")
public class AdminRegisterApply {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String contactName;

    private String companyName;

    private String email;

    private String username;

    private String password;

    private String purpose;

    private String verifyCode;

    private Integer applyStatus;

    private Long reviewBy;

    private LocalDateTime reviewTime;

    private String reviewReason;

    private Integer deleted;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
