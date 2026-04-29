package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jianwei.supervision.dto.driver.DriverDocumentSaveRequest;
import com.jianwei.supervision.entity.DriverDocument;
import com.jianwei.supervision.mapper.DriverDocumentMapper;
import com.jianwei.supervision.service.DriverDocumentService;
import com.jianwei.supervision.vo.driver.DriverDocumentVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class DriverDocumentServiceImpl implements DriverDocumentService {
    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private final DriverDocumentMapper driverDocumentMapper;

    public DriverDocumentServiceImpl(DriverDocumentMapper driverDocumentMapper) {
        this.driverDocumentMapper = driverDocumentMapper;
    }

    @Override
    public List<DriverDocumentVO> list(Long driverId) {
        return driverDocumentMapper.selectList(new LambdaQueryWrapper<DriverDocument>().eq(DriverDocument::getDriverId, driverId).eq(DriverDocument::getDeleted, 0).orderByAsc(DriverDocument::getId))
                .stream().map(d -> new DriverDocumentVO(d.getDocName(), Integer.valueOf(1).equals(d.getUploadStatus()), d.getFileUrl())).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(DriverDocumentSaveRequest request) {
        DriverDocument doc = new DriverDocument(); fill(doc, request); doc.setDeleted(0); driverDocumentMapper.insert(doc); return doc.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, DriverDocumentSaveRequest request) {
        DriverDocument doc = get(id); fill(doc, request); driverDocumentMapper.updateById(doc);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        DriverDocument doc = get(id); doc.setDeleted(1); driverDocumentMapper.updateById(doc);
    }

    private DriverDocument get(Long id) {
        DriverDocument doc = driverDocumentMapper.selectById(id);
        if (doc == null || Integer.valueOf(1).equals(doc.getDeleted())) throw new IllegalArgumentException("证件材料不存在");
        return doc;
    }

    private void fill(DriverDocument doc, DriverDocumentSaveRequest r) {
        doc.setDriverId(r.getDriverId()); doc.setDocType(r.getDocType()); doc.setDocName(r.getDocName()); doc.setFileUrl(r.getFileUrl());
        doc.setUploadStatus(r.getUploadStatus() == null ? 0 : r.getUploadStatus()); doc.setExpireDate(r.getExpireDate() == null || r.getExpireDate().isBlank() ? null : LocalDate.parse(r.getExpireDate(), DF));
        doc.setRemark(r.getRemark()); if (Integer.valueOf(1).equals(doc.getUploadStatus())) doc.setUploadTime(LocalDateTime.now());
    }
}
