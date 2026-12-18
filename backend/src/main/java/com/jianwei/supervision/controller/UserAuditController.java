package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.dto.user.UserAuditQueryRequest;
import com.jianwei.supervision.dto.user.UpdateUserStatusRequest;
import com.jianwei.supervision.service.UserAuditService;
import com.jianwei.supervision.vo.user.UserAuditItemVO;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/users")
public class UserAuditController {
    private final UserAuditService userAuditService;

    public UserAuditController(UserAuditService userAuditService) {
        this.userAuditService = userAuditService;
    }

    @GetMapping
    public ApiResponse<PageResponse<UserAuditItemVO>> page(UserAuditQueryRequest request) {
        return ApiResponse.success(userAuditService.page(request, UserContextHolder.getUserId()));
    }

    @PutMapping("/{id}/status")
    public ApiResponse<Object> updateStatus(@PathVariable Long id, @RequestBody UpdateUserStatusRequest request) {
        userAuditService.updateStatus(id, request.getStatus(), UserContextHolder.getUserId());
        return ApiResponse.success();
    }
}
