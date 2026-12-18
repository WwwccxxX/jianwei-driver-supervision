package com.jianwei.supervision.service;

import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.dto.driver.DriverSelfProfileUpdateRequest;
import com.jianwei.supervision.dto.violation.ViolationAppealRequest;
import com.jianwei.supervision.dto.violation.ViolationQueryRequest;
import com.jianwei.supervision.vo.driver.DriverDocumentVO;
import com.jianwei.supervision.vo.driver.DriverProfileVO;
import com.jianwei.supervision.vo.report.MonthlyReportVO;
import com.jianwei.supervision.vo.violation.ViolationClipExportVO;
import com.jianwei.supervision.vo.violation.ViolationManageItemVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

public interface DriverPortalService {
    PageResponse<ViolationManageItemVO> violations(Long userId, ViolationQueryRequest request);
    PageResponse<MonthlyReportVO> monthlyReports(Long userId, Long page, Long pageSize);
    void markMonthlyReportRead(Long userId, Long reportId);
    Map<String, Object> home(Long userId);
    Map<String, Object> trips(Long userId, String date, String risk);
    Map<String, Object> startTrip(Long userId);
    Map<String, Object> endTrip(Long userId);
    Map<String, Object> currentMonitor(Long userId);
    DriverProfileVO profile(Long userId);
    void updateProfile(Long userId, DriverSelfProfileUpdateRequest request);
    String uploadAvatar(Long userId, MultipartFile file);
    List<DriverDocumentVO> uploadDocument(Long userId, String docName, MultipartFile file);
    MonthlyReportVO monthlyReportDetail(Long userId, Long reportId);
    void submitViolationAppeal(Long userId, Long violationId, ViolationAppealRequest request);
    ViolationClipExportVO exportViolationClip(Long userId, Long violationId);
    com.jianwei.supervision.vo.violation.ViolationPlaybackVO violationPlayback(Long userId, Long violationId);
}
