package com.jianwei.supervision.service;

import com.jianwei.supervision.dto.ai.AiChatAskRequest;
import com.jianwei.supervision.vo.ai.AiChatAskResponse;
import com.jianwei.supervision.vo.ai.AiChatSessionVO;

import java.util.List;

public interface AiChatService {
    List<AiChatSessionVO> listSessions(Long userId);
    AiChatAskResponse ask(AiChatAskRequest request, Long userId);
    AiChatAskResponse saveConversation(Long sessionId, String question, String answer, Long userId);
}
