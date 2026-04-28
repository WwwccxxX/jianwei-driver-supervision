package com.jianwei.supervision.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AdminApplyRequest {

    @NotBlank(message = "姓名不能为空")
    @Size(max = 64, message = "姓名长度不能超过64个字符")
    private String contactName;

    @Size(max = 128, message = "企业名称长度不能超过128个字符")
    private String companyName;

    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    private String email;

    @Size(max = 64, message = "申请账号长度不能超过64个字符")
    private String username;

    @Size(min = 6, max = 32, message = "密码长度需在6到32位之间")
    private String password;

    @NotBlank(message = "需求说明不能为空")
    @Size(max = 500, message = "需求说明长度不能超过500个字符")
    private String purpose;

    @Size(max = 16, message = "验证码长度不能超过16个字符")
    private String verifyCode;
}
