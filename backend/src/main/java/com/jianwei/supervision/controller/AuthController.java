package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.dto.auth.AdminApplyRequest;
import com.jianwei.supervision.dto.auth.LoginRequest;
import com.jianwei.supervision.dto.auth.ReviewAdminApplyRequest;
import com.jianwei.supervision.dto.auth.SendVerifyCodeRequest;
import com.jianwei.supervision.dto.auth.UpdateCurrentUserRequest;
import com.jianwei.supervision.dto.auth.ChangePasswordRequest;
import com.jianwei.supervision.service.AuthService;
import com.jianwei.supervision.vo.auth.AdminApplyListItemVO;
import com.jianwei.supervision.vo.auth.AdminApplyResponse;
import com.jianwei.supervision.vo.auth.CurrentUserResponse;
import com.jianwei.supervision.vo.auth.LoginResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpServletRequest) {
        return ApiResponse.success(authService.login(request, resolveClientIp(httpServletRequest)));
    }

    @PostMapping("/apply/verify-code")
    public ApiResponse<Object> sendApplyVerifyCode(@Valid @RequestBody SendVerifyCodeRequest request) {
        authService.sendApplyVerifyCode(request);
        return ApiResponse.success("验证码已发送，请注意查收邮箱", null);
    }

    @PostMapping("/apply")
    public ApiResponse<AdminApplyResponse> submitAdminApply(@Valid @RequestBody AdminApplyRequest request) {
        return ApiResponse.success(authService.submitAdminApply(request));
    }

    @GetMapping("/me")
    public ApiResponse<CurrentUserResponse> me() {
        return ApiResponse.success(authService.currentUser(UserContextHolder.getUserId()));
    }

    @PutMapping("/me")
    public ApiResponse<Object> updateMe(@RequestBody UpdateCurrentUserRequest request) {
        authService.updateCurrentUser(UserContextHolder.getUserId(), request);
        return ApiResponse.success();
    }

    @PostMapping("/change-password")
    public ApiResponse<Object> changePassword(@RequestBody ChangePasswordRequest request) {
        authService.changePassword(UserContextHolder.getUserId(), request);
        return ApiResponse.success();
    }

    @PostMapping("/logout")
    public ApiResponse<Object> logout() {
        authService.logout(UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @GetMapping("/applies")
    public ApiResponse<List<AdminApplyListItemVO>> applies(@RequestParam(required = false) Integer status) {
        return ApiResponse.success(authService.listApplies(status, UserContextHolder.getUserId()));
    }

    @PostMapping("/applies/{id}/review")
    public ApiResponse<Object> review(@PathVariable Long id, @Valid @RequestBody ReviewAdminApplyRequest request) {
        authService.reviewApply(id, request, UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
