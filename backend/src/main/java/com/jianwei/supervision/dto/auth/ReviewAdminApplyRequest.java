package com.jianwei.supervision.dto.auth;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReviewAdminApplyRequest {
    @NotNull(message = "审核状态不能为空")
    private Integer status;

    @Size(max = 255, message = "审核说明长度不能超过255个字符")
    private String reason;
}
