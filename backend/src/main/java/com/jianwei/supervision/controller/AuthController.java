package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.dto.auth.AdminApplyRequest;
import com.jianwei.supervision.dto.auth.LoginRequest;
import com.jianwei.supervision.service.AuthService;
import com.jianwei.supervision.vo.auth.AdminApplyResponse;
import com.jianwei.supervision.vo.auth.LoginResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpServletRequest) {
        return ApiResponse.success(authService.login(request, resolveClientIp(httpServletRequest)));
    }

    @PostMapping("/apply")
    public ApiResponse<AdminApplyResponse> submitAdminApply(@Valid @RequestBody AdminApplyRequest request) {
        return ApiResponse.success(authService.submitAdminApply(request));
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
