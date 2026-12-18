package com.jianwei.supervision.service;

import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.dto.report.MonthlyReportSaveRequest;
import com.jianwei.supervision.vo.report.MonthlyReportVO;

public interface MonthlyReportService {
    PageResponse<MonthlyReportVO> page(Long driverId, Long page, Long pageSize, Long currentUserId);
    MonthlyReportVO detail(Long id, Long currentUserId);
    Long create(MonthlyReportSaveRequest request, Long currentUserId);
    void update(Long id, MonthlyReportSaveRequest request, Long currentUserId);
    void delete(Long id, Long currentUserId);
    MonthlyReportVO forceRegenerate(Long driverId, String reportMonth, Long currentUserId, String modelName);
    int publishCurrentMonthReports(Long currentUserId, String modelName);
}
