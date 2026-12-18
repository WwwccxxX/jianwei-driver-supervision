package com.jianwei.supervision.vo.ai;

import lombok.Data;

@Data
public class AiChatAskResponse {
    private Long sessionId;
    private AiChatMessageVO userMessage;
    private AiChatMessageVO aiMessage;
}
