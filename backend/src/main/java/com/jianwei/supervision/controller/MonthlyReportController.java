package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.dto.report.MonthlyReportSaveRequest;
import com.jianwei.supervision.service.MonthlyReportService;
import com.jianwei.supervision.vo.report.MonthlyReportVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/monthly-reports")
public class MonthlyReportController {
    private final MonthlyReportService monthlyReportService;

    public MonthlyReportController(MonthlyReportService monthlyReportService) {
        this.monthlyReportService = monthlyReportService;
    }

    @GetMapping
    public ApiResponse<PageResponse<MonthlyReportVO>> page(@RequestParam(required = false) Long driverId,
                                                           @RequestParam(defaultValue = "1") Long page,
                                                           @RequestParam(defaultValue = "10") Long pageSize) {
        return ApiResponse.success(monthlyReportService.page(driverId, page, pageSize));
    }

    @GetMapping("/{id}")
    public ApiResponse<MonthlyReportVO> detail(@PathVariable Long id) {
        return ApiResponse.success(monthlyReportService.detail(id));
    }

    @PostMapping
    public ApiResponse<Object> create(@Valid @RequestBody MonthlyReportSaveRequest request) {
        return ApiResponse.success(Map.of("id", monthlyReportService.create(request)));
    }

    @PutMapping("/{id}")
    public ApiResponse<Object> update(@PathVariable Long id, @Valid @RequestBody MonthlyReportSaveRequest request) {
        monthlyReportService.update(id, request);
        return ApiResponse.success();
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Object> delete(@PathVariable Long id) {
        monthlyReportService.delete(id);
        return ApiResponse.success();
    }
}
