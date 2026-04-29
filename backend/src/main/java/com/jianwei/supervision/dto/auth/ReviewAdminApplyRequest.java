package com.jianwei.supervision.dto.auth;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ReviewAdminApplyRequest {
    @NotNull(message = "审核状态不能为空")
    private Integer status;
    private String reason;
    private Long reviewBy;
}
