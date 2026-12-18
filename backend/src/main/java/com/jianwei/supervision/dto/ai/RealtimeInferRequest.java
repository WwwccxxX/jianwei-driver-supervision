package com.jianwei.supervision.dto.ai;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RealtimeInferRequest {
    @NotBlank(message = "图片数据不能为空")
    private String imageBase64;
    private String sessionId;
    private Long timestamp;
    private Double continuousDriveHours;
}
