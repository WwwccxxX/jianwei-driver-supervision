package com.jianwei.supervision.dto.violation;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ViolationCreateRequest {
    @NotBlank
    private String tripId;
    @NotNull
    @Min(1)
    @Max(4)
    private Integer violationType;
    @NotBlank
    private String violationDesc;
    @NotNull
    @Min(1)
    @Max(4)
    private Integer dangerLevel;
    @NotBlank
    private String startTime;
    private String endTime;
    private Integer durationSeconds;
    @Min(0)
    @Max(100)
    private Integer confidence;
}
