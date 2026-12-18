package com.jianwei.supervision.config;

import com.jianwei.supervision.common.TripSafetyScoreCalculator;
import com.jianwei.supervision.entity.*;
import com.jianwei.supervision.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

@Component
@Profile("demo")
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {
    private final SysUserMapper users;
    private final DriverProfileMapper drivers;
    private final VehicleInfoMapper vehicles;
    private final DriverVehicleBindMapper bindings;
    private final DrivingSessionMapper sessions;
    private final ViolationRecordMapper events;
    private final DriverSafetyProfileMapper scores;
    private final MonthlyReportMapper reports;
    private final AnnouncementMapper announcements;
    private final PasswordEncoder encoder;

    @Value("${JW_DEMO_PASSWORD}")
    private String demoPassword;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(String... args) {
        if (users.selectCount(null) > 0) return;
        if (demoPassword == null || demoPassword.isBlank() || demoPassword.length() < 10) {
            throw new IllegalArgumentException("首次演示请通过 JW_DEMO_PASSWORD 设置至少 10 位本地密码");
        }
        createUser("demo_super", 1, "演示超级管理员");
        SysUser manager = createUser("demo_manager", 2, "演示管理员");
        SysUser user = createUser("demo_driver", 3, "演示驾驶员");
        LocalDateTime start = LocalDateTime.now().minusDays(1).withNano(0);

        DriverProfile driver = new DriverProfile();
        driver.setUserId(user.getId());
        driver.setCreatedBy(manager.getId());
        driver.setEmployeeId(user.getUsername());
        driver.setIdCardNo("DEMO-ID-01");
        driver.setLicenseNo("DEMO-LICENSE-01");
        driver.setLicenseType("C1");
        driver.setHireDate(start.toLocalDate().minusMonths(6));
        driver.setDeleted(0);
        drivers.insert(driver);

        VehicleInfo car = new VehicleInfo();
        car.setPlateNo("DEMO-CAR-01");
        car.setVehicleType("示例车辆");
        car.setStatus(1);
        car.setDeleted(0);
        vehicles.insert(car);

        DriverVehicleBind bind = new DriverVehicleBind();
        bind.setDriverId(driver.getId());
        bind.setVehicleId(car.getId());
        bind.setBindStartTime(start.minusMonths(1));
        bind.setIsCurrent(1);
        bind.setDeleted(0);
        bindings.insert(bind);

        ViolationRecord event = new ViolationRecord();
        event.setViolationType(4);
        event.setViolationDesc("smoking|抽烟|演示事件");
        event.setDangerLevel(2);
        event.setConfidence(new BigDecimal("0.8800"));
        event.setStartTime(start.plusMinutes(10));
        event.setEndTime(event.getStartTime().plusSeconds(2));
        event.setDurationSeconds(2);
        event.setDeleted(0);

        DrivingSession trip = new DrivingSession();
        trip.setDriverId(driver.getId());
        trip.setVehicleId(car.getId());
        trip.setStartTime(start);
        trip.setEndTime(start.plusMinutes(30));
        trip.setDurationSeconds(1800);
        trip.setStreamOnlineStatus(0);
        trip.setLastStreamHeartbeatTime(trip.getEndTime());
        trip.setSessionScore(BigDecimal.valueOf(TripSafetyScoreCalculator.calculateScore(List.of(event))));
        trip.setViolationCount(1);
        trip.setDeleted(0);
        sessions.insert(trip);

        event.setSessionId(trip.getId());
        events.insert(event);

        DriverSafetyProfile score = new DriverSafetyProfile();
        score.setDriverId(driver.getId());
        score.setProfileStatus(0);
        score.setProfileScore(trip.getSessionScore());
        score.setRiskTagsJson("[]");
        score.setTrendJson("[]");
        score.setSummary("演示档案，含一条合成事件");
        score.setLastCalculatedTime(trip.getEndTime());
        score.setDeleted(0);
        scores.insert(score);

        MonthlyReport report = new MonthlyReport();
        report.setDriverId(driver.getId());
        report.setReportMonth(YearMonth.from(start).toString());
        report.setReportTitle("驾驶月报（演示）");
        report.setAvgSessionScore(trip.getSessionScore());
        report.setTotalViolations(1);
        report.setReportMarkdown("本月示例行程 30 分钟，含一条分心事件。数据仅用于演示页面。");
        report.setReadStatus(0);
        report.setDeleted(0);
        reports.insert(report);

        Announcement note = new Announcement();
        note.setPublisherId(manager.getId());
        note.setTitle("车队演示公告");
        note.setAuthorName(manager.getRealName());
        note.setContent("请在静止环境中体验监测流程，查看行程和事件详情。");
        note.setType("通知");
        note.setStatus(1);
        note.setIsPinned(1);
        note.setPublishTime(LocalDateTime.now());
        note.setReadCount(0);
        note.setDeleted(0);
        announcements.insert(note);
    }

    private SysUser createUser(String login, int role, String name) {
        SysUser user = new SysUser();
        user.setUsername(login);
        user.setRole(role);
        user.setRealName(name);
        user.setEmail(login + "@example.invalid");
        user.setPassword(encoder.encode(demoPassword));
        user.setStatus(1);
        user.setIsOnline(0);
        user.setDeleted(0);
        users.insert(user);
        return user;
    }
}
