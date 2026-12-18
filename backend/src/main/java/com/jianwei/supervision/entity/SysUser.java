package com.jianwei.supervision.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    private String password;

    private Integer role;

    private String realName;

    private String email;

    private String phone;

    private String avatarUrl;

    private Integer status;

    private Integer isOnline;

    private LocalDateTime lastLoginTime;

    private String lastLoginIp;

    private String remark;

    private Integer deleted;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    public boolean isEnabledUser() {
        return Integer.valueOf(1).equals(status) && Integer.valueOf(0).equals(deleted);
    }
}
