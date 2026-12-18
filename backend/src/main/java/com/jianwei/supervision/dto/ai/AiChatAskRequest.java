package com.jianwei.supervision.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AiChatAskRequest {
    private Long sessionId;
    @NotBlank(message = "问题不能为空")
    @Size(max = 4000, message = "问题长度不能超过4000")
    private String content;
}
