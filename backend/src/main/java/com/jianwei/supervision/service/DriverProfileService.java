package com.jianwei.supervision.service;

import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.dto.driver.DriverQueryRequest;
import com.jianwei.supervision.dto.driver.DriverSaveRequest;
import com.jianwei.supervision.vo.driver.DriverDocumentVO;
import com.jianwei.supervision.vo.driver.DriverProfileVO;

import java.util.List;
import java.util.Map;

public interface DriverProfileService {
    PageResponse<DriverProfileVO> page(DriverQueryRequest request, Long operatorId);
    DriverProfileVO detail(Long id, Long operatorId);
    Long create(DriverSaveRequest request, Long operatorId);
    void update(Long id, DriverSaveRequest request, Long operatorId);
    void updateStatus(Long id, Boolean enabled, Long operatorId);
    void delete(Long id, Long operatorId);
    List<DriverDocumentVO> documents(Long id, Long operatorId);
    Map<String, Object> safetyProfile(Long id, Long operatorId);
    List<String> monthlyReports(Long id, Long operatorId);
}
