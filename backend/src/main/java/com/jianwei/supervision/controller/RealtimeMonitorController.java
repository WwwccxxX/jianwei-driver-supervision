package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.dto.ai.AlgorithmEventIngestRequest;
import com.jianwei.supervision.dto.ai.RealtimeInferRequest;
import com.jianwei.supervision.service.AlgorithmEventIngestService;
import com.jianwei.supervision.service.DriverRealtimeService;
import com.jianwei.supervision.service.RealtimeMonitorService;
import com.jianwei.supervision.vo.driver.DriverRealtimeDetailVO;
import com.jianwei.supervision.vo.driver.DriverRealtimeSessionVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/realtime-monitor")
@RequiredArgsConstructor
public class RealtimeMonitorController {

    private final RealtimeMonitorService realtimeMonitorService;
    private final DriverRealtimeService driverRealtimeService;
    private final AlgorithmEventIngestService algorithmEventIngestService;

    @PostMapping("/infer-frame")
    public ApiResponse<Map<String, Object>> inferFrame(@Valid @RequestBody RealtimeInferRequest request) {
        return ApiResponse.success(realtimeMonitorService.inferFrame(request));
    }

    @PostMapping("/events/ingest")
    public ApiResponse<Map<String, Object>> ingestEvent(@Valid @RequestBody AlgorithmEventIngestRequest request) {
        return ApiResponse.success(algorithmEventIngestService.ingest(request));
    }

    @GetMapping("/sessions")
    public ApiResponse<java.util.List<DriverRealtimeSessionVO>> sessions() {
        return ApiResponse.success(driverRealtimeService.activeSessions(UserContextHolder.getUserId()));
    }

    @GetMapping("/sessions/{driverId}/viewer")
    public ApiResponse<DriverRealtimeSessionVO> viewer(@PathVariable Long driverId) {
        return ApiResponse.success(driverRealtimeService.viewerSession(driverId, UserContextHolder.getUserId()));
    }

    @GetMapping("/sessions/{driverId}/detail")
    public ApiResponse<DriverRealtimeDetailVO> detail(@PathVariable Long driverId) {
        return ApiResponse.success(driverRealtimeService.realtimeDetail(driverId, UserContextHolder.getUserId()));
    }
}
