package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.service.SystemSettingsService;
import com.jianwei.supervision.vo.settings.SystemSettingsVO;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/system-settings")
public class SystemSettingsController {
    private final SystemSettingsService systemSettingsService;

    public SystemSettingsController(SystemSettingsService systemSettingsService) {
        this.systemSettingsService = systemSettingsService;
    }

    @GetMapping
    public ApiResponse<SystemSettingsVO> detail() {
        return ApiResponse.success(systemSettingsService.detail(UserContextHolder.getUserId()));
    }

    @PutMapping
    public ApiResponse<Object> save(@RequestBody SystemSettingsVO request) {
        systemSettingsService.save(request, UserContextHolder.getUserId());
        return ApiResponse.success();
    }
}
