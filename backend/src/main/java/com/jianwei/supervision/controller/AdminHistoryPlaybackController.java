package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.service.AdminHistoryPlaybackService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/history-playback")
@RequiredArgsConstructor
public class AdminHistoryPlaybackController {

    private final AdminHistoryPlaybackService adminHistoryPlaybackService;

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> list(@RequestParam(required = false) String date,
                                                       @RequestParam(required = false) String risk) {
        return ApiResponse.success(adminHistoryPlaybackService.list(UserContextHolder.getUserId(), date, risk));
    }

    @GetMapping("/{sessionId}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long sessionId) {
        return ApiResponse.success(adminHistoryPlaybackService.detail(sessionId, UserContextHolder.getUserId()));
    }
}
