package com.jianwei.supervision.dto.violation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ViolationAppealReviewRequest {
    @NotNull
    @Min(1)
    @Max(2)
    private Integer status;
    @Size(max = 255)
    private String reason;
}
