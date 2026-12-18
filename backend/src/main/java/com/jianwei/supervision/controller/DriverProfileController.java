package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.dto.driver.DriverQueryRequest;
import com.jianwei.supervision.dto.driver.DriverSaveRequest;
import com.jianwei.supervision.dto.driver.DriverStatusUpdateRequest;
import com.jianwei.supervision.service.DriverProfileService;
import com.jianwei.supervision.vo.driver.DriverDocumentVO;
import com.jianwei.supervision.vo.driver.DriverProfileVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/drivers")
public class DriverProfileController {

    private final DriverProfileService driverProfileService;

    public DriverProfileController(DriverProfileService driverProfileService) {
        this.driverProfileService = driverProfileService;
    }

    @GetMapping
    public ApiResponse<PageResponse<DriverProfileVO>> page(DriverQueryRequest request) {
        return ApiResponse.success(driverProfileService.page(request, UserContextHolder.getUserId()));
    }

    @GetMapping("/{id}")
    public ApiResponse<DriverProfileVO> detail(@PathVariable Long id) {
        return ApiResponse.success(driverProfileService.detail(id, UserContextHolder.getUserId()));
    }

    @PostMapping
    public ApiResponse<Object> create(@Valid @RequestBody DriverSaveRequest request) {
        return ApiResponse.success(Map.of("id", driverProfileService.create(request, UserContextHolder.getUserId())));
    }

    @PutMapping("/{id}")
    public ApiResponse<Object> update(@PathVariable Long id, @Valid @RequestBody DriverSaveRequest request) {
        driverProfileService.update(id, request, UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<Object> updateStatus(@PathVariable Long id, @Valid @RequestBody DriverStatusUpdateRequest request) {
        driverProfileService.updateStatus(id, request.getEnabled(), UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Object> delete(@PathVariable Long id) {
        driverProfileService.delete(id, UserContextHolder.getUserId());
        return ApiResponse.success();
    }

    @GetMapping("/{id}/documents")
    public ApiResponse<List<DriverDocumentVO>> documents(@PathVariable Long id) {
        return ApiResponse.success(driverProfileService.documents(id, UserContextHolder.getUserId()));
    }

    @GetMapping("/{id}/safety-profile")
    public ApiResponse<Map<String, Object>> safetyProfile(@PathVariable Long id) {
        return ApiResponse.success(driverProfileService.safetyProfile(id, UserContextHolder.getUserId()));
    }

    @GetMapping("/{id}/monthly-reports")
    public ApiResponse<List<String>> monthlyReports(@PathVariable Long id) {
        return ApiResponse.success(driverProfileService.monthlyReports(id, UserContextHolder.getUserId()));
    }
}
