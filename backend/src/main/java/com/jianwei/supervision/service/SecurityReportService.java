package com.jianwei.supervision.service;

import com.jianwei.supervision.dto.report.FleetReportGenerateRequest;
import com.jianwei.supervision.vo.report.FleetReportVO;
import com.jianwei.supervision.vo.report.SecurityReportOverviewVO;

public interface SecurityReportService {
    SecurityReportOverviewVO overview(Long userId);
    FleetReportVO latestFleetReport(Long userId, String rangeType);
    FleetReportVO regenerateFleetReport(Long userId, FleetReportGenerateRequest request);
}
