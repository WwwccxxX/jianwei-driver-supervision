package com.jianwei.supervision.service;

import com.jianwei.supervision.dto.driver.DriverDocumentSaveRequest;
import com.jianwei.supervision.vo.driver.DriverDocumentVO;

import java.util.List;

public interface DriverDocumentService {
    List<DriverDocumentVO> list(Long driverId);
    Long create(DriverDocumentSaveRequest request);
    void update(Long id, DriverDocumentSaveRequest request);
    void delete(Long id);
}
