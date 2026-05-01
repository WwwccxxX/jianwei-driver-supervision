package com.jianwei.supervision.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jianwei.supervision.entity.*;
import com.jianwei.supervision.mapper.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Component
public class DataSeeder implements CommandLineRunner {

    private final SysUserMapper sysUserMapper;
    private final DriverProfileMapper driverProfileMapper;
    private final VehicleInfoMapper vehicleInfoMapper;
    private final DriverVehicleBindMapper bindMapper;
    private final MonitorStreamMapper monitorStreamMapper;
    private final AnnouncementMapper announcementMapper;
    private final DriverDocumentMapper driverDocumentMapper;
    private final DriverSafetyProfileMapper safetyProfileMapper;
    private final MonthlyReportMapper monthlyReportMapper;
    private final MonthlyReportContentMapper monthlyReportContentMapper;
    private final ViolationRecordMapper violationRecordMapper;
    private final ViolationDetailMapper violationDetailMapper;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(SysUserMapper sysUserMapper, DriverProfileMapper driverProfileMapper,
                      VehicleInfoMapper vehicleInfoMapper, DriverVehicleBindMapper bindMapper,
                      MonitorStreamMapper monitorStreamMapper, AnnouncementMapper announcementMapper,
                      DriverDocumentMapper driverDocumentMapper, DriverSafetyProfileMapper safetyProfileMapper,
                      MonthlyReportMapper monthlyReportMapper, MonthlyReportContentMapper monthlyReportContentMapper, ViolationRecordMapper violationRecordMapper,
                      ViolationDetailMapper violationDetailMapper, PasswordEncoder passwordEncoder) {
        this.sysUserMapper = sysUserMapper;
        this.driverProfileMapper = driverProfileMapper;
        this.vehicleInfoMapper = vehicleInfoMapper;
        this.bindMapper = bindMapper;
        this.monitorStreamMapper = monitorStreamMapper;
        this.announcementMapper = announcementMapper;
        this.driverDocumentMapper = driverDocumentMapper;
        this.safetyProfileMapper = safetyProfileMapper;
        this.monthlyReportMapper = monthlyReportMapper;
        this.monthlyReportContentMapper = monthlyReportContentMapper;
        this.violationRecordMapper = violationRecordMapper;
        this.violationDetailMapper = violationDetailMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        seedAdmin();
        repairSeedUserPasswords();
        if (driverProfileMapper.selectCount(new LambdaQueryWrapper<DriverProfile>().eq(DriverProfile::getDeleted, 0)) == 0) {
            seedDrivers();
        }
        if (announcementMapper.selectCount(new LambdaQueryWrapper<Announcement>().eq(Announcement::getDeleted, 0)) == 0) {
            seedAnnouncements();
        }
    }

    private void seedAdmin() {
        SysUser admin = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, "wcxt").last("limit 1"));
        if (admin == null) {
            admin = new SysUser();
            admin.setUsername("wcxt");
            admin.setPassword(passwordEncoder.encode("111"));
            admin.setRole(1);
            admin.setRealName("超级管理员");
            admin.setEmail("admin@example.com");
            admin.setPhone("13800000000");
            admin.setStatus(1);
            admin.setDeleted(0);
            sysUserMapper.insert(admin);
        } else if (!admin.getPassword().startsWith("$2a$") && !admin.getPassword().startsWith("$2b$")) {
            admin.setPassword(passwordEncoder.encode("111"));
            sysUserMapper.updateById(admin);
        }
    }

    private void seedDrivers() {
        SysUser admin = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, "wcxt").last("limit 1"));
        seedDriver(admin.getId(), "driver01", "张建军", "zhang.jj@fleet.com", "13800128890", "EMP88021", "A1", "粤A·88888", true, 2, List.of("2026.04", "2026.03"));
        seedDriver(admin.getId(), "driver02", "李伟强", "li.wq@fleet.com", "13922341234", "EMP88025", "A2", "粤B·77777", false, 5, List.of("2026.04", "2026.03"));
        seedDriver(admin.getId(), "driver03", "孙梅", "sun.m@fleet.com", "13544552233", "EMP90011", "B2", "粤B·11223", true, 0, List.of());
    }

    private void repairSeedUserPasswords() {
        repairSeedUserPassword("wcxt", "111");
        repairSeedUserPassword("driver01", "123456");
        repairSeedUserPassword("driver02", "123456");
        repairSeedUserPassword("driver03", "123456");
    }

    private void repairSeedUserPassword(String username, String rawPassword) {
        SysUser user = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username)
                .eq(SysUser::getDeleted, 0)
                .last("limit 1"));
        if (user == null || isBcryptPassword(user.getPassword())) {
            return;
        }
        user.setPassword(passwordEncoder.encode(rawPassword));
        sysUserMapper.updateById(user);
    }

    private boolean isBcryptPassword(String password) {
        return password != null && (password.startsWith("$2a$") || password.startsWith("$2b$") || password.startsWith("$2y$"));
    }

    private void seedDriver(Long adminId, String username, String realName, String email, String phone, String employeeId,
                            String licenseType, String plateNo, boolean online, int violations, List<String> reports) {
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode("123456"));
        user.setRole(3);
        user.setRealName(realName);
        user.setEmail(email);
        user.setPhone(phone);
        user.setAvatarUrl("https://api.dicebear.com/7.x/avataaars/svg?seed=" + username);
        user.setStatus(1);
        user.setDeleted(0);
        user.setLastLoginTime(LocalDateTime.now().minusDays(1));
        sysUserMapper.insert(user);

        DriverProfile driver = new DriverProfile();
        driver.setUserId(user.getId());
        driver.setCreatedBy(adminId);
        driver.setEmployeeId(employeeId);
        driver.setIdCardNo("44010019900101" + employeeId.substring(employeeId.length() - 2));
        driver.setLicenseNo("LIC" + employeeId);
        driver.setLicenseType(licenseType);
        driver.setGender(1);
        driver.setBirthDate(LocalDate.of(1990, 1, 1));
        driver.setAddress("广东省广州市天河区示例地址");
        driver.setHireDate(LocalDate.of(2020, 5, 12));
        driver.setPhotoUrl(user.getAvatarUrl());
        driver.setDeleted(0);
        driverProfileMapper.insert(driver);

        VehicleInfo vehicle = new VehicleInfo();
        vehicle.setPlateNo(plateNo);
        vehicle.setVehicleType("大型客车");
        vehicle.setBrandModel("宇通客车");
        vehicle.setDeviceSn("DEV-" + employeeId);
        vehicle.setCameraChannelNo("CH-01");
        vehicle.setStatus(1);
        vehicle.setDeleted(0);
        vehicleInfoMapper.insert(vehicle);

        DriverVehicleBind bind = new DriverVehicleBind();
        bind.setDriverId(driver.getId());
        bind.setVehicleId(vehicle.getId());
        bind.setBindStartTime(LocalDateTime.now().minusMonths(1));
        bind.setIsCurrent(1);
        bind.setDeleted(0);
        bindMapper.insert(bind);

        MonitorStream stream = new MonitorStream();
        stream.setDriverId(driver.getId());
        stream.setVehicleId(vehicle.getId());
        stream.setStreamName(realName + "实时监控");
        stream.setStreamUrl("https://example.com/live/" + username + ".flv");
        stream.setStreamProtocol("flv");
        stream.setIsOnline(online ? 1 : 0);
        stream.setLastHeartbeatTime(LocalDateTime.now().minusMinutes(online ? 1 : 30));
        stream.setDeleted(0);
        monitorStreamMapper.insert(stream);

        seedDocuments(driver.getId());
        seedSafetyProfile(driver.getId(), online ? 1 : 0);
        reports.forEach(month -> seedMonthlyReport(driver.getId(), month, violations));
        if (violations > 0) {
            seedViolation(driver.getId(), "分心驾驶告警", 2);
        }
    }

    private void seedDocuments(Long driverId) {
        List<String[]> defs = List.of(
                new String[]{"id_card_front", "身份证正面"}, new String[]{"id_card_back", "身份证反面"},
                new String[]{"license_main", "驾驶员正页"}, new String[]{"license_sub", "驾驶员副页"},
                new String[]{"health_cert", "健康证明"}, new String[]{"contract", "岗位合约"}
        );
        for (String[] def : defs) {
            DriverDocument doc = new DriverDocument();
            doc.setDriverId(driverId);
            doc.setDocType(def[0]);
            doc.setDocName(def[1]);
            doc.setUploadStatus(1);
            doc.setFileUrl("https://example.com/files/" + driverId + "/" + def[0] + ".jpg");
            doc.setUploadTime(LocalDateTime.now().minusDays(10));
            doc.setDeleted(0);
            driverDocumentMapper.insert(doc);
        }
    }

    private void seedSafetyProfile(Long driverId, int status) {
        DriverSafetyProfile profile = new DriverSafetyProfile();
        profile.setDriverId(driverId);
        profile.setProfileStatus(status);
        profile.setRiskTagsJson("[]");
        profile.setTrendJson("[]");
        profile.setSummary(status == 1 ? "当前驾驶习惯整体稳定" : "安全画像生成中");
        profile.setLastCalculatedTime(LocalDateTime.now().minusHours(2));
        profile.setDeleted(0);
        safetyProfileMapper.insert(profile);
    }

    private void seedMonthlyReport(Long driverId, String month, int violations) {
        MonthlyReport report = new MonthlyReport();
        report.setDriverId(driverId);
        report.setReportMonth(month);
        report.setReportTitle(month + " 月度安全报告");
        report.setReportSummary("本月驾驶表现整体稳定");
        report.setTotalViolations(violations);
        report.setGenerateStatus(1);
        report.setPushStatus(1);
        report.setGenerateTime(LocalDateTime.now().minusDays(3));
        report.setPushTime(LocalDateTime.now().minusDays(2));
        report.setDeleted(0);
        monthlyReportMapper.insert(report);

        MonthlyReportContent content = new MonthlyReportContent();
        content.setReportId(report.getId());
        content.setReportJson("{}");
        content.setDeleted(0);
        monthlyReportContentMapper.insert(content);
    }

    private void seedViolation(Long driverId, String name, int level) {
        ViolationRecord violation = new ViolationRecord();
        violation.setDriverId(driverId);
        violation.setViolationType(name);
        violation.setOccurTime(LocalDateTime.now().minusDays(2));
        violation.setDeleted(0);
        violationRecordMapper.insert(violation);

        ViolationDetail detail = new ViolationDetail();
        detail.setViolationId(violation.getId());
        detail.setViolationName(name);
        detail.setDangerLevel(level);
        detail.setDeleted(0);
        violationDetailMapper.insert(detail);
    }

    private void seedAnnouncements() {
        insertAnnouncement("今日驾驶前核验已完成，请确认班次信息", "系统已为您完成今日驾驶资质、车辆状态与排班匹配校验。", "notice", "调度中心", true, 86);
        insertAnnouncement("检测到昨日存在 1 条待确认违规记录", "系统已识别到 1 条待确认违规记录，当前已进入人工复核流程。", "alert", "安全风控引擎", true, 64);
        insertAnnouncement("本周安全评分已更新", "您的本周综合安全评分已更新为 96 分。", "assessment", "安全评估中心", false, 112);
        insertAnnouncement("五一节前行车要求已发布", "节前高峰期间将加强长时驾驶、分心行为与超速行为监测。", "policy", "合规办公室", false, 203);
        insertAnnouncement("车载终端固件将于今晚自动更新", "今晚将进行车载终端静默升级。", "internal", "设备运维中心", false, 157);
    }

    private void insertAnnouncement(String title, String content, String type, String author, boolean pinned, int readCount) {
        Announcement announcement = new Announcement();
        announcement.setTitle(title);
        announcement.setContent(content);
        announcement.setType(type);
        announcement.setAuthorName(author);
        announcement.setPublisherId(1L);
        announcement.setIsPinned(pinned ? 1 : 0);
        announcement.setStatus(1);
        announcement.setPublishTime(LocalDateTime.now().minusHours(2));
        announcement.setReadCount(readCount);
        announcement.setDeleted(0);
        announcementMapper.insert(announcement);
    }
}
