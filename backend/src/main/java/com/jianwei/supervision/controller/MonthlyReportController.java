package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.dto.report.MonthlyReportSaveRequest;
import com.jianwei.supervision.service.MonthlyReportService;
import com.jianwei.supervision.vo.report.MonthlyReportVO;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/monthly-reports")
public class MonthlyReportController {
    private static final Logger log = LoggerFactory.getLogger(MonthlyReportController.class);
    private final MonthlyReportService monthlyReportService;

    public MonthlyReportController(MonthlyReportService monthlyReportService) {
        this.monthlyReportService = monthlyReportService;
    }

    @GetMapping
    public ApiResponse<PageResponse<MonthlyReportVO>> page(@RequestParam(required = false) Long driverId,
                                                           @RequestParam(defaultValue = "1") Long page,
                                                           @RequestParam(defaultValue = "10") Long pageSize) {
        return ApiResponse.success(monthlyReportService.page(driverId, page, pageSize, UserContextHolder.getUserId()));
    }

    @GetMapping("/{id}")
    public ApiResponse<MonthlyReportVO> detail(@PathVariable Long id) {
        return ApiResponse.success(monthlyReportService.detail(id, UserContextHolder.getUserId()));
    }

    @PostMapping("/publish-current-month")
    public ApiResponse<Object> publishCurrentMonth(@RequestParam(required = false) String modelName) {
        return ApiResponse.success(Map.of("count", monthlyReportService.publishCurrentMonthReports(UserContextHolder.getUserId(), modelName)));
    }

    @PostMapping("/publish-single")
    public ApiResponse<Object> publishSingle(@RequestParam Long driverId, 
                                            @RequestParam String reportMonth,
                                            @RequestParam(required = false) String modelName) {
        log.info("[MonthlyReport] single publish request: driverId={}, month={}, model={}", driverId, reportMonth, modelName);
        monthlyReportService.forceRegenerate(driverId, reportMonth, UserContextHolder.getUserId(), modelName);
        return ApiResponse.success("发布成功");
    }

    @PostMapping
    public ApiResponse<Object> create(@Valid @RequestBody MonthlyReportSaveRequest request) {
        return ApiResponse.success(Map.of("id", monthlyReportService.create(request, UserContextHolder.getUserId())));
    }

    @PutMapping("/{id}")
    public ApiResponse<Object> update(@PathVariable Long id, @Valid @RequestBody MonthlyReportSaveRequest request) {
        monthlyReportService.update(id, request, UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Object> delete(@PathVariable Long id) {
        monthlyReportService.delete(id, UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @PostMapping("/regenerate")
    public ApiResponse<MonthlyReportVO> regenerate(@RequestParam Long driverId,
                                                   @RequestParam String reportMonth,
                                                   @RequestParam(required = false) String modelName) {
        return ApiResponse.success(monthlyReportService.forceRegenerate(driverId, reportMonth, UserContextHolder.getUserId(), modelName));
    }
}
