package com.jianwei.supervision.dto.driver;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DriverSaveRequest {
    private Long userId;
    @NotNull(message = "创建人不能为空")
    private Long createdBy;
    @NotBlank(message = "姓名不能为空")
    private String name;
    @NotBlank(message = "工号不能为空")
    private String employeeId;
    @NotBlank(message = "身份证号不能为空")
    private String idCardNo;
    private String licenseNo;
    private String licenseType;
    private Integer gender;
    private String birthDate;
    private String address;
    private String emergencyContact;
    private String emergencyPhone;
    private String hireDate;
    private String photoUrl;
    private Integer status;
    private String lastMedicalCheck;
    private String email;
    private String phone;
    private String avatarUrl;
    private String password;
}
