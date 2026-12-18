package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.dto.report.FleetReportGenerateRequest;
import com.jianwei.supervision.service.SecurityReportService;
import com.jianwei.supervision.vo.report.FleetReportVO;
import com.jianwei.supervision.vo.report.SecurityReportOverviewVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/security-reports")
public class SecurityReportController {
    private final SecurityReportService securityReportService;

    public SecurityReportController(SecurityReportService securityReportService) {
        this.securityReportService = securityReportService;
    }

    @GetMapping("/overview")
    public ApiResponse<SecurityReportOverviewVO> overview() {
        return ApiResponse.success(securityReportService.overview(UserContextHolder.getUserId()));
    }

    @GetMapping("/fleet/latest")
    public ApiResponse<FleetReportVO> latestFleetReport(@RequestParam(required = false) String rangeType) {
        return ApiResponse.success(securityReportService.latestFleetReport(UserContextHolder.getUserId(), rangeType));
    }

    @PostMapping("/fleet/regenerate")
    public ApiResponse<FleetReportVO> regenerateFleetReport(@RequestBody(required = false) FleetReportGenerateRequest request) {
        return ApiResponse.success(securityReportService.regenerateFleetReport(UserContextHolder.getUserId(), request));
    }
}
