package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.dto.driver.DriverDocumentSaveRequest;
import com.jianwei.supervision.service.DriverDocumentService;
import com.jianwei.supervision.vo.driver.DriverDocumentVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/driver-documents")
public class DriverDocumentController {
    private final DriverDocumentService driverDocumentService;

    public DriverDocumentController(DriverDocumentService driverDocumentService) {
        this.driverDocumentService = driverDocumentService;
    }

    @GetMapping
    public ApiResponse<List<DriverDocumentVO>> list(@RequestParam Long driverId) {
        return ApiResponse.success(driverDocumentService.list(driverId));
    }

    @PostMapping
    public ApiResponse<Object> create(@Valid @RequestBody DriverDocumentSaveRequest request) {
        return ApiResponse.success(Map.of("id", driverDocumentService.create(request)));
    }

    @PutMapping("/{id}")
    public ApiResponse<Object> update(@PathVariable Long id, @Valid @RequestBody DriverDocumentSaveRequest request) {
        driverDocumentService.update(id, request);
        return ApiResponse.success();
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Object> delete(@PathVariable Long id) {
        driverDocumentService.delete(id);
        return ApiResponse.success();
    }
}
