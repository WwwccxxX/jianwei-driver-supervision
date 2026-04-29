package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.dto.report.MonthlyReportSaveRequest;
import com.jianwei.supervision.entity.MonthlyReport;
import com.jianwei.supervision.mapper.MonthlyReportMapper;
import com.jianwei.supervision.service.MonthlyReportService;
import com.jianwei.supervision.vo.report.MonthlyReportVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
public class MonthlyReportServiceImpl implements MonthlyReportService {
    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final MonthlyReportMapper monthlyReportMapper;

    public MonthlyReportServiceImpl(MonthlyReportMapper monthlyReportMapper) {
        this.monthlyReportMapper = monthlyReportMapper;
    }

    @Override
    public PageResponse<MonthlyReportVO> page(Long driverId, Long page, Long pageSize) {
        Page<MonthlyReport> p = monthlyReportMapper.selectPage(new Page<>(page, pageSize), new LambdaQueryWrapper<MonthlyReport>().eq(MonthlyReport::getDeleted, 0).eq(driverId != null, MonthlyReport::getDriverId, driverId).orderByDesc(MonthlyReport::getReportMonth));
        return new PageResponse<>(p.getRecords().stream().map(this::toVO).toList(), p.getTotal(), page, pageSize);
    }

    @Override
    public MonthlyReportVO detail(Long id) { return toVO(get(id)); }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(MonthlyReportSaveRequest request) { MonthlyReport r = new MonthlyReport(); fill(r, request); r.setDeleted(0); monthlyReportMapper.insert(r); return r.getId(); }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, MonthlyReportSaveRequest request) { MonthlyReport r = get(id); fill(r, request); monthlyReportMapper.updateById(r); }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) { MonthlyReport r = get(id); r.setDeleted(1); monthlyReportMapper.updateById(r); }

    private MonthlyReport get(Long id) {
        MonthlyReport r = monthlyReportMapper.selectById(id);
        if (r == null || Integer.valueOf(1).equals(r.getDeleted())) throw new IllegalArgumentException("月报不存在");
        return r;
    }

    private void fill(MonthlyReport r, MonthlyReportSaveRequest req) {
        r.setDriverId(req.getDriverId()); r.setReportMonth(req.getReportMonth()); r.setReportTitle(req.getReportTitle()); r.setReportSummary(req.getReportSummary());
        r.setAvgSessionScore(req.getAvgSessionScore() == null || req.getAvgSessionScore().isBlank() ? null : new BigDecimal(req.getAvgSessionScore())); r.setTotalViolations(req.getTotalViolations());
        r.setReportJson(req.getReportJson()); r.setPdfUrl(req.getPdfUrl()); r.setGenerateStatus(req.getGenerateStatus() == null ? 1 : req.getGenerateStatus()); r.setPushStatus(req.getPushStatus() == null ? 0 : req.getPushStatus());
        if (Integer.valueOf(1).equals(r.getGenerateStatus()) && r.getGenerateTime() == null) r.setGenerateTime(LocalDateTime.now());
        if (Integer.valueOf(1).equals(r.getPushStatus()) && r.getPushTime() == null) r.setPushTime(LocalDateTime.now());
    }

    private MonthlyReportVO toVO(MonthlyReport r) {
        MonthlyReportVO vo = new MonthlyReportVO();
        vo.setId(r.getId()); vo.setDriverId(r.getDriverId()); vo.setReportMonth(r.getReportMonth()); vo.setReportTitle(r.getReportTitle()); vo.setReportSummary(r.getReportSummary());
        vo.setAvgSessionScore(r.getAvgSessionScore() == null ? null : r.getAvgSessionScore().toPlainString()); vo.setTotalViolations(r.getTotalViolations()); vo.setReportJson(r.getReportJson()); vo.setPdfUrl(r.getPdfUrl());
        vo.setGenerateStatus(r.getGenerateStatus()); vo.setPushStatus(r.getPushStatus()); vo.setGenerateTime(r.getGenerateTime() == null ? null : r.getGenerateTime().format(DTF)); vo.setPushTime(r.getPushTime() == null ? null : r.getPushTime().format(DTF));
        return vo;
    }
}
