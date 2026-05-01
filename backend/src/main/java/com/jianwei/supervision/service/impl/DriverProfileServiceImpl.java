package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.dto.driver.DriverQueryRequest;
import com.jianwei.supervision.dto.driver.DriverSaveRequest;
import com.jianwei.supervision.entity.*;
import com.jianwei.supervision.mapper.*;
import com.jianwei.supervision.service.DriverProfileService;
import com.jianwei.supervision.vo.driver.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class DriverProfileServiceImpl implements DriverProfileService {
    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final DriverProfileMapper driverProfileMapper;
    private final SysUserMapper sysUserMapper;
    private final DriverVehicleBindMapper bindMapper;
    private final VehicleInfoMapper vehicleInfoMapper;
    private final MonitorStreamMapper monitorStreamMapper;
    private final ViolationRecordMapper violationRecordMapper;
    private final ViolationDetailMapper violationDetailMapper;
    private final DrivingSessionMapper drivingSessionMapper;
    private final DriverDocumentMapper driverDocumentMapper;
    private final DriverSafetyProfileMapper safetyProfileMapper;
    private final MonthlyReportMapper monthlyReportMapper;
    private final PasswordEncoder passwordEncoder;

    public DriverProfileServiceImpl(DriverProfileMapper driverProfileMapper, SysUserMapper sysUserMapper,
                                    DriverVehicleBindMapper bindMapper, VehicleInfoMapper vehicleInfoMapper,
                                    MonitorStreamMapper monitorStreamMapper, ViolationRecordMapper violationRecordMapper,
                                    ViolationDetailMapper violationDetailMapper, DrivingSessionMapper drivingSessionMapper,
                                    DriverDocumentMapper driverDocumentMapper, DriverSafetyProfileMapper safetyProfileMapper,
                                    MonthlyReportMapper monthlyReportMapper, PasswordEncoder passwordEncoder) {
        this.driverProfileMapper = driverProfileMapper; this.sysUserMapper = sysUserMapper; this.bindMapper = bindMapper;
        this.vehicleInfoMapper = vehicleInfoMapper; this.monitorStreamMapper = monitorStreamMapper;
        this.violationRecordMapper = violationRecordMapper; this.violationDetailMapper = violationDetailMapper; this.drivingSessionMapper = drivingSessionMapper; this.driverDocumentMapper = driverDocumentMapper;
        this.safetyProfileMapper = safetyProfileMapper; this.monthlyReportMapper = monthlyReportMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public PageResponse<DriverProfileVO> page(DriverQueryRequest req) {
        Page<DriverProfile> p = driverProfileMapper.selectPage(new Page<>(req.getPage(), req.getPageSize()),
                new LambdaQueryWrapper<DriverProfile>().eq(DriverProfile::getDeleted, 0)
                        .eq(req.getLicenseType() != null && !req.getLicenseType().isBlank(), DriverProfile::getLicenseType, req.getLicenseType())
                        .orderByDesc(DriverProfile::getId));
        List<DriverProfileVO> list = p.getRecords().stream().map(this::toVO).filter(v -> match(v, req)).toList();
        return new PageResponse<>(list, p.getTotal(), req.getPage(), req.getPageSize());
    }

    @Override
    public DriverProfileVO detail(Long id) {
        DriverProfileVO vo = toVO(get(id));
        vo.setViolations(violationRecordMapper.selectList(new LambdaQueryWrapper<ViolationRecord>()
                .eq(ViolationRecord::getDriverId, id).eq(ViolationRecord::getDeleted, 0)
                .orderByDesc(ViolationRecord::getOccurTime).last("limit 20")).stream()
                .map(this::toViolationVO).toList());
        vo.setDocs(documents(id));
        vo.setMonthlyReports(monthlyReports(id));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(DriverSaveRequest req) {
        SysUser user = new SysUser();
        user.setUsername(req.getEmployeeId().toLowerCase()); user.setPassword(passwordEncoder.encode(req.getPassword() == null || req.getPassword().isBlank() ? "123456" : req.getPassword()));
        user.setRole(3); user.setRealName(req.getName()); user.setEmail(req.getEmail()); user.setPhone(req.getPhone()); user.setAvatarUrl(req.getAvatarUrl()); user.setStatus(1); user.setDeleted(0);
        sysUserMapper.insert(user);
        DriverProfile d = new DriverProfile(); fill(d, req); d.setUserId(user.getId()); d.setDeleted(0);
        driverProfileMapper.insert(d); initDocs(d.getId()); initProfile(d.getId()); return d.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, DriverSaveRequest req) {
        DriverProfile d = get(id); fill(d, req); driverProfileMapper.updateById(d);
        SysUser u = sysUserMapper.selectById(d.getUserId()); if (u != null) { u.setRealName(req.getName()); u.setEmail(req.getEmail()); u.setPhone(req.getPhone()); u.setAvatarUrl(req.getAvatarUrl()); sysUserMapper.updateById(u); }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        DriverProfile d = get(id); d.setDeleted(1); driverProfileMapper.updateById(d);
        SysUser u = sysUserMapper.selectById(d.getUserId()); if (u != null) { u.setDeleted(1); sysUserMapper.updateById(u); }
    }

    @Override
    public List<DriverDocumentVO> documents(Long id) {
        return driverDocumentMapper.selectList(new LambdaQueryWrapper<DriverDocument>().eq(DriverDocument::getDriverId, id).eq(DriverDocument::getDeleted, 0).orderByAsc(DriverDocument::getId))
                .stream().map(d -> new DriverDocumentVO(d.getDocName(), Integer.valueOf(1).equals(d.getUploadStatus()), d.getFileUrl())).toList();
    }

    @Override
    public Map<String, Object> safetyProfile(Long id) {
        DriverSafetyProfile p = safetyProfileMapper.selectOne(new LambdaQueryWrapper<DriverSafetyProfile>().eq(DriverSafetyProfile::getDriverId, id).eq(DriverSafetyProfile::getDeleted, 0).last("limit 1"));
        return Map.of("status", p != null && Integer.valueOf(1).equals(p.getProfileStatus()) ? "ready" : "processing", "scoreTrend", List.of(), "riskTags", List.of(), "summary", p == null || p.getSummary() == null ? "" : p.getSummary());
    }

    @Override
    public List<String> monthlyReports(Long id) {
        return monthlyReportMapper.selectList(new LambdaQueryWrapper<MonthlyReport>().eq(MonthlyReport::getDriverId, id).eq(MonthlyReport::getDeleted, 0).orderByDesc(MonthlyReport::getReportMonth))
                .stream().map(MonthlyReport::getReportMonth).toList();
    }

    private DriverProfile get(Long id) {
        DriverProfile d = driverProfileMapper.selectById(id);
        if (d == null || Integer.valueOf(1).equals(d.getDeleted())) throw new IllegalArgumentException("驾驶员不存在");
        return d;
    }

    private DriverProfileVO toVO(DriverProfile d) {
        SysUser u = sysUserMapper.selectById(d.getUserId());
        DriverProfileVO vo = new DriverProfileVO();
        vo.setId(d.getId()); vo.setName(u == null ? "" : u.getRealName()); vo.setEmployeeId(d.getEmployeeId()); vo.setAvatar(u == null ? null : u.getAvatarUrl()); vo.setPhone(u == null ? null : u.getPhone()); vo.setEmail(u == null ? null : u.getEmail());
        vo.setEntryDate(fmt(d.getHireDate())); vo.setIsOnline(monitorStreamMapper.selectCount(new LambdaQueryWrapper<MonitorStream>().eq(MonitorStream::getDriverId, d.getId()).eq(MonitorStream::getDeleted, 0).eq(MonitorStream::getIsOnline, 1)) > 0);
        vo.setVehiclePlate(plate(d.getId())); vo.setTags(tags(d.getId())); vo.setPassword("******"); vo.setLicenseType(d.getLicenseType()); vo.setLastLogin(u == null ? null : fmt(u.getLastLoginTime())); vo.setTotalTrips(totalTrips(d.getId())); vo.setTotalViolations(totalViolations(d.getId()));
        vo.setGender(gender(d.getGender())); vo.setAge(d.getBirthDate() == null ? null : Period.between(d.getBirthDate(), LocalDate.now()).getYears()); vo.setAddress(d.getAddress()); vo.setSafetyProfileStatus(profileStatus(d.getId()));
        vo.setViolations(new ArrayList<>()); vo.setDocs(new ArrayList<>()); vo.setMonthlyReports(new ArrayList<>()); return vo;
    }

    private DriverViolationVO toViolationVO(ViolationRecord record) {
        ViolationDetail detail = violationDetailMapper.selectOne(new LambdaQueryWrapper<ViolationDetail>()
                .eq(ViolationDetail::getViolationId, record.getId())
                .eq(ViolationDetail::getDeleted, 0)
                .last("limit 1"));
        String name = detail != null && detail.getViolationName() != null ? detail.getViolationName() : record.getViolationType();
        Integer level = detail == null ? null : detail.getDangerLevel();
        return new DriverViolationVO("VIO_" + record.getId(), fmt(record.getOccurTime()), name, risk(level));
    }

    private void fill(DriverProfile d, DriverSaveRequest r) {
        d.setCreatedBy(r.getCreatedBy()); d.setEmployeeId(r.getEmployeeId()); d.setIdCardNo(r.getIdCardNo()); d.setLicenseNo(r.getLicenseNo()); d.setLicenseType(r.getLicenseType()); d.setGender(r.getGender()); d.setBirthDate(parse(r.getBirthDate()));
        d.setAddress(r.getAddress()); d.setHireDate(parse(r.getHireDate())); d.setPhotoUrl(r.getPhotoUrl());
    }

    private void initDocs(Long id) {
        List<String[]> defs = List.of(new String[]{"id_card_front","身份证正面"}, new String[]{"id_card_back","身份证反面"}, new String[]{"license_main","驾驶员正页"}, new String[]{"license_sub","驾驶员副页"}, new String[]{"health_cert","健康证明"}, new String[]{"contract","岗位合约"});
        for (String[] def : defs) { DriverDocument d = new DriverDocument(); d.setDriverId(id); d.setDocType(def[0]); d.setDocName(def[1]); d.setUploadStatus(0); d.setDeleted(0); driverDocumentMapper.insert(d); }
    }

    private void initProfile(Long id) { DriverSafetyProfile p = new DriverSafetyProfile(); p.setDriverId(id); p.setProfileStatus(0); p.setDeleted(0); safetyProfileMapper.insert(p); }
    private boolean match(DriverProfileVO v, DriverQueryRequest r) { if (r.getKeyword() == null || r.getKeyword().isBlank()) return true; String k = r.getKeyword().toLowerCase(); return hit(v.getName(), k) || hit(v.getEmployeeId(), k) || hit(v.getVehiclePlate(), k) || hit(v.getPhone(), k); }
    private boolean hit(String s, String k) { return s != null && s.toLowerCase().contains(k); }
    private String plate(Long id) { DriverVehicleBind b = bindMapper.selectOne(new LambdaQueryWrapper<DriverVehicleBind>().eq(DriverVehicleBind::getDriverId, id).eq(DriverVehicleBind::getDeleted, 0).eq(DriverVehicleBind::getIsCurrent, 1).last("limit 1")); if (b == null) return ""; VehicleInfo v = vehicleInfoMapper.selectById(b.getVehicleId()); return v == null ? "" : v.getPlateNo(); }
    private List<String> tags(Long driverId) { List<String> t = new ArrayList<>(); if (totalViolations(driverId) == 0) t.add("文明驾驶员"); if (monitorStreamMapper.selectCount(new LambdaQueryWrapper<MonitorStream>().eq(MonitorStream::getDriverId, driverId).eq(MonitorStream::getDeleted, 0).eq(MonitorStream::getIsOnline, 1)) > 0) t.add("在线监控"); if (t.isEmpty()) t.add("在档驾驶员"); return t; }
    private int totalTrips(Long driverId) { return Math.toIntExact(drivingSessionMapper.selectCount(new LambdaQueryWrapper<DrivingSession>().eq(DrivingSession::getDriverId, driverId).eq(DrivingSession::getDeleted, 0))); }
    private int totalViolations(Long driverId) { return Math.toIntExact(violationRecordMapper.selectCount(new LambdaQueryWrapper<ViolationRecord>().eq(ViolationRecord::getDriverId, driverId).eq(ViolationRecord::getDeleted, 0))); }
    private String profileStatus(Long id) { DriverSafetyProfile p = safetyProfileMapper.selectOne(new LambdaQueryWrapper<DriverSafetyProfile>().eq(DriverSafetyProfile::getDriverId, id).eq(DriverSafetyProfile::getDeleted, 0).last("limit 1")); return p != null && Integer.valueOf(1).equals(p.getProfileStatus()) ? "ready" : "processing"; }
    private String gender(Integer g) { if (Integer.valueOf(1).equals(g)) return "男"; if (Integer.valueOf(2).equals(g)) return "女"; return "未知"; }
    private String risk(Integer d) { if (d == null) return "低风险"; if (d >= 3) return "高风险"; return d == 2 ? "中风险" : "低风险"; }
    private String fmt(LocalDate d) { return d == null ? null : DF.format(d); }
    private String fmt(java.time.LocalDateTime d) { return d == null ? null : DTF.format(d); }
    private LocalDate parse(String s) { return s == null || s.isBlank() ? null : LocalDate.parse(s, DF); }
}
