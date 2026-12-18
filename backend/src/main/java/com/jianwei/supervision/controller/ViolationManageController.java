package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.dto.violation.ViolationAppealRequest;
import com.jianwei.supervision.dto.violation.ViolationAppealReviewRequest;
import com.jianwei.supervision.dto.violation.ViolationCreateRequest;
import com.jianwei.supervision.dto.violation.ViolationQueryRequest;
import com.jianwei.supervision.service.ViolationManageService;
import com.jianwei.supervision.vo.violation.ViolationManageItemVO;
import com.jianwei.supervision.vo.violation.ViolationClipExportVO;
import com.jianwei.supervision.vo.violation.ViolationPlaybackVO;
import com.jianwei.supervision.vo.violation.ViolationStatsVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/violations")
public class ViolationManageController {
    private final ViolationManageService violationManageService;

    public ViolationManageController(ViolationManageService violationManageService) {
        this.violationManageService = violationManageService;
    }

    @GetMapping
    public ApiResponse<PageResponse<ViolationManageItemVO>> page(ViolationQueryRequest request) {
        return ApiResponse.success(violationManageService.page(request, UserContextHolder.getUserId()));
    }

    @GetMapping("/stats")
    public ApiResponse<ViolationStatsVO> stats() {
        return ApiResponse.success(violationManageService.stats(UserContextHolder.getUserId()));
    }

    @GetMapping("/{id}/playback")
    public ApiResponse<ViolationPlaybackVO> playback(@PathVariable Long id) {
        return ApiResponse.success(violationManageService.playback(id, UserContextHolder.getUserId()));
    }

    @PostMapping("/{id}/clip-export")
    public ApiResponse<ViolationClipExportVO> exportClip(@PathVariable Long id) {
        return ApiResponse.success(violationManageService.exportClip(id, UserContextHolder.getUserId()));
    }

    @PostMapping
    public ApiResponse<Object> create(@Valid @RequestBody ViolationCreateRequest request) {
        violationManageService.create(request, UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Object> delete(@PathVariable Long id) {
        violationManageService.delete(id, UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @PostMapping("/{id}/appeal")
    public ApiResponse<Object> appeal(@PathVariable Long id, @Valid @RequestBody ViolationAppealRequest request) {
        violationManageService.submitAppeal(id, request, UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @PostMapping("/{appealId}/appeal/review")
    public ApiResponse<Object> reviewAppeal(@PathVariable("appealId") Long appealId, @Valid @RequestBody ViolationAppealReviewRequest request) {
        violationManageService.reviewAppeal(appealId, request, UserContextHolder.getUserId());
        return ApiResponse.success();
    }
}
