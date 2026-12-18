package com.jianwei.supervision.dto.violation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ViolationAppealRequest {
    @NotBlank
    @Size(max = 500)
    private String reason;
}
