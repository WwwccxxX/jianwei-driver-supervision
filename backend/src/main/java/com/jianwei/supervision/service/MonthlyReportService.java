package com.jianwei.supervision.service;

import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.dto.report.MonthlyReportSaveRequest;
import com.jianwei.supervision.vo.report.MonthlyReportVO;

public interface MonthlyReportService {
    PageResponse<MonthlyReportVO> page(Long driverId, Long page, Long pageSize);
    MonthlyReportVO detail(Long id);
    Long create(MonthlyReportSaveRequest request);
    void update(Long id, MonthlyReportSaveRequest request);
    void delete(Long id);
}
