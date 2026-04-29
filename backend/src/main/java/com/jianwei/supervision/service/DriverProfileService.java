package com.jianwei.supervision.service;

import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.dto.driver.DriverQueryRequest;
import com.jianwei.supervision.dto.driver.DriverSaveRequest;
import com.jianwei.supervision.vo.driver.DriverDocumentVO;
import com.jianwei.supervision.vo.driver.DriverProfileVO;

import java.util.List;
import java.util.Map;

public interface DriverProfileService {
    PageResponse<DriverProfileVO> page(DriverQueryRequest request);
    DriverProfileVO detail(Long id);
    Long create(DriverSaveRequest request);
    void update(Long id, DriverSaveRequest request);
    void delete(Long id);
    List<DriverDocumentVO> documents(Long id);
    Map<String, Object> safetyProfile(Long id);
    List<String> monthlyReports(Long id);
}
