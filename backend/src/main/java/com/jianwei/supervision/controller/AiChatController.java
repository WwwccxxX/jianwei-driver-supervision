package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.dto.ai.AiChatAskRequest;
import com.jianwei.supervision.service.AiChatService;
import com.jianwei.supervision.vo.ai.AiChatAskResponse;
import com.jianwei.supervision.vo.ai.AiChatSessionVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/ai-chat")
public class AiChatController {

    private final AiChatService aiChatService;

    public AiChatController(AiChatService aiChatService) {
        this.aiChatService = aiChatService;
    }

    @GetMapping("/sessions")
    public ApiResponse<List<AiChatSessionVO>> listSessions() {
        return ApiResponse.success(aiChatService.listSessions(UserContextHolder.getUserId()));
    }

    @PostMapping("/ask")
    public ApiResponse<AiChatAskResponse> ask(@Valid @RequestBody AiChatAskRequest request) {
        return ApiResponse.success(aiChatService.ask(request, UserContextHolder.getUserId()));
    }
}
