package com.jianwei.supervision.dto.driver;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DriverRealtimeVideoUploadRequest {
    @NotBlank(message = "sessionId不能为空")
    private String sessionId;
    @NotBlank(message = "videoBase64不能为空")
    private String videoBase64;
    private String fileName;
    private String mimeType;
}
