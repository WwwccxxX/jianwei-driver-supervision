package com.jianwei.supervision.dto.driver;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DriverStatusUpdateRequest {
    @NotNull(message = "enabled不能为空")
    private Boolean enabled;
}
