package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.common.UserContextHolder;
import com.jianwei.supervision.dto.driver.DriverRealtimeHeartbeatRequest;
import com.jianwei.supervision.dto.driver.DriverSelfProfileUpdateRequest;
import com.jianwei.supervision.dto.violation.ViolationAppealRequest;
import com.jianwei.supervision.dto.violation.ViolationQueryRequest;
import com.jianwei.supervision.service.DriverPortalService;
import com.jianwei.supervision.service.DriverRealtimeService;
import com.jianwei.supervision.vo.driver.DriverDocumentVO;
import com.jianwei.supervision.vo.driver.DriverProfileVO;
import com.jianwei.supervision.vo.driver.DriverRealtimeSessionVO;
import com.jianwei.supervision.vo.report.MonthlyReportVO;
import com.jianwei.supervision.vo.violation.ViolationClipExportVO;
import com.jianwei.supervision.vo.violation.ViolationManageItemVO;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/driver")
public class DriverPortalController {
    private final DriverPortalService driverPortalService;
    private final DriverRealtimeService driverRealtimeService;

    public DriverPortalController(DriverPortalService driverPortalService, DriverRealtimeService driverRealtimeService) {
        this.driverPortalService = driverPortalService;
        this.driverRealtimeService = driverRealtimeService;
    }

    @GetMapping("/home")
    public ApiResponse<Map<String, Object>> home() {
        return ApiResponse.success(driverPortalService.home(UserContextHolder.getUserId()));
    }

    @GetMapping("/trips")
    public ApiResponse<Map<String, Object>> trips(@RequestParam(required = false) String date,
                                                   @RequestParam(required = false) String risk) {
        return ApiResponse.success(driverPortalService.trips(UserContextHolder.getUserId(), date, risk));
    }

    @PostMapping("/trips/start")
    public ApiResponse<Map<String, Object>> startTrip() {
        return ApiResponse.success(driverPortalService.startTrip(UserContextHolder.getUserId()));
    }

    @PostMapping("/trips/end")
    public ApiResponse<Map<String, Object>> endTrip() {
        return ApiResponse.success(driverPortalService.endTrip(UserContextHolder.getUserId()));
    }

    @GetMapping("/monitor")
    public ApiResponse<Map<String, Object>> monitor() {
        return ApiResponse.success(driverPortalService.currentMonitor(UserContextHolder.getUserId()));
    }

    @GetMapping("/monitor/current")
    public ApiResponse<Map<String, Object>> currentMonitor() {
        return ApiResponse.success(driverPortalService.currentMonitor(UserContextHolder.getUserId()));
    }

    @PostMapping("/realtime/start")
    public ApiResponse<DriverRealtimeSessionVO> startRealtime() {
        try {
            try {
                driverPortalService.startTrip(UserContextHolder.getUserId());
            } catch (IllegalArgumentException | IllegalStateException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new IllegalStateException("开始行程失败：" + (ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage()), ex);
            }

            try {
                return ApiResponse.success(driverRealtimeService.startDriverSession(UserContextHolder.getUserId()));
            } catch (IllegalArgumentException | IllegalStateException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new IllegalStateException("创建实时会话失败：" + (ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage()), ex);
            }
        } catch (IllegalArgumentException | IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("启动实时监控失败：" + (ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage()), ex);
        }
    }

    @GetMapping("/realtime/current")
    public ApiResponse<DriverRealtimeSessionVO> currentRealtime() {
        return ApiResponse.success(driverRealtimeService.currentDriverSession(UserContextHolder.getUserId()));
    }

    @PostMapping("/realtime/heartbeat")
    public ApiResponse<DriverRealtimeSessionVO> heartbeat(@RequestBody DriverRealtimeHeartbeatRequest request) {
        return ApiResponse.success(driverRealtimeService.heartbeat(UserContextHolder.getUserId(), request));
    }

    @PostMapping("/realtime/stop")
    public ApiResponse<Void> stopRealtime(@RequestBody DriverRealtimeHeartbeatRequest request) {
        driverRealtimeService.stopDriverSession(UserContextHolder.getUserId(), request.getSessionId());
        driverPortalService.endTrip(UserContextHolder.getUserId());
        return ApiResponse.success(null);
    }

    @GetMapping("/profile")
    public ApiResponse<DriverProfileVO> profile() {
        return ApiResponse.success(driverPortalService.profile(UserContextHolder.getUserId()));
    }

    @RequestMapping(value = "/profile", method = {RequestMethod.PUT, RequestMethod.POST})
    public ApiResponse<Void> updateProfile(@RequestBody DriverSelfProfileUpdateRequest request) {
        driverPortalService.updateProfile(UserContextHolder.getUserId(), request);
        return ApiResponse.success(null);
    }

    @PostMapping("/profile/avatar/upload")
    public ApiResponse<Map<String, String>> uploadAvatar(@RequestParam("file") MultipartFile file) {
        String avatarUrl = driverPortalService.uploadAvatar(UserContextHolder.getUserId(), file);
        return ApiResponse.success(Map.of("avatarUrl", avatarUrl));
    }

    @PostMapping("/profile/documents/upload")
    public ApiResponse<List<com.jianwei.supervision.vo.driver.DriverDocumentVO>> uploadDocument(@RequestParam String docName,
                                                                                                 @RequestParam("file") MultipartFile file) {
        return ApiResponse.success(driverPortalService.uploadDocument(UserContextHolder.getUserId(), docName, file));
    }

    @GetMapping("/violations")
    public ApiResponse<PageResponse<ViolationManageItemVO>> violations(ViolationQueryRequest request) {
        return ApiResponse.success(driverPortalService.violations(UserContextHolder.getUserId(), request));
    }

    @GetMapping("/violations/{id}/playback")
    public ApiResponse<com.jianwei.supervision.vo.violation.ViolationPlaybackVO> violationPlayback(@PathVariable Long id) {
        return ApiResponse.success(driverPortalService.violationPlayback(UserContextHolder.getUserId(), id));
    }

    @PostMapping("/violations/{id}/appeal")
    public ApiResponse<Void> appeal(@PathVariable Long id, @Valid @RequestBody ViolationAppealRequest request) {
        driverPortalService.submitViolationAppeal(UserContextHolder.getUserId(), id, request);
        return ApiResponse.success(null);
    }

    @PostMapping("/violations/{id}/clip-export")
    public ApiResponse<ViolationClipExportVO> exportViolationClip(@PathVariable Long id) {
        return ApiResponse.success(driverPortalService.exportViolationClip(UserContextHolder.getUserId(), id));
    }

    @GetMapping("/monthly-reports")
    public ApiResponse<PageResponse<MonthlyReportVO>> monthlyReports(@RequestParam(defaultValue = "1") Long page,
                                                                     @RequestParam(defaultValue = "10") Long pageSize) {
        return ApiResponse.success(driverPortalService.monthlyReports(UserContextHolder.getUserId(), page, pageSize));
    }

    @GetMapping("/monthly-reports/{reportId}")
    public ApiResponse<MonthlyReportVO> monthlyReportDetail(@PathVariable Long reportId) {
        return ApiResponse.success(driverPortalService.monthlyReportDetail(UserContextHolder.getUserId(), reportId));
    }

    @PostMapping("/monthly-reports/{reportId}/read")
    public ApiResponse<Void> markMonthlyReportRead(@PathVariable Long reportId) {
        driverPortalService.markMonthlyReportRead(UserContextHolder.getUserId(), reportId);
        return ApiResponse.success(null);
    }
}
