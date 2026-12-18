package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.dto.news.SmartNewsStreamRequest;
import com.jianwei.supervision.service.SmartNewsService;
import com.jianwei.supervision.vo.news.SmartNewsVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/news")
public class SmartNewsController {
    private final SmartNewsService smartNewsService;

    public SmartNewsController(SmartNewsService smartNewsService) {
        this.smartNewsService = smartNewsService;
    }

    @GetMapping
    public ApiResponse<SmartNewsVO> summary(@RequestParam(required = false) String query) {
        return ApiResponse.success(smartNewsService.summary(query));
    }

    @PostMapping("/stream")
    public SseEmitter stream(@RequestBody(required = false) SmartNewsStreamRequest request) {
        String query = request == null ? null : request.getQuery();
        String sessionId = request == null ? null : request.getSessionId();
        return smartNewsService.stream(query, sessionId, UserContextHolder.getUserId());
    }

    @GetMapping("/ping")
    public ApiResponse<String> ping(@RequestParam(required = false) String query) {
        return ApiResponse.success(smartNewsService.ping(query));
    }
}
