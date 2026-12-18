package com.jianwei.supervision.service.impl;

import com.jianwei.supervision.common.*;
import com.jianwei.supervision.dto.ai.*;
import com.jianwei.supervision.dto.violation.*;
import com.jianwei.supervision.entity.*;
import com.jianwei.supervision.mapper.*;
import com.jianwei.supervision.service.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.*;

public class Regression {
    static int n=0, smsCount=0;
    static final ViolationRecordMapper records = new ViolationRecordMapper();
    static final ViolationAppealMapper appeals = new ViolationAppealMapper();
    static final DrivingSessionMapper sessions = new DrivingSessionMapper();
    static final DriverProfileMapper drivers = new DriverProfileMapper();
    static final SysUserMapper users = new SysUserMapper();
    static final NotificationMapper notes = new NotificationMapper();
    static final TripViolationSummary totals = new TripViolationSummary(sessions, records);
    static final DrivingSession trip = new DrivingSession();
    static final VodRecordingService video = new VodRecordingService() {
        public Map<String,Object> resolveRecording(Long s, Long r, String a, String b) {return Map.of();}
        public Map<String,Object> resolveRecording(Long s, Long r, String f, String a, String b) {return Map.of();}
    };
    static final ViolationManageServiceImpl service = new ViolationManageServiceImpl(
        records,appeals,drivers,sessions,users,new VehicleInfoMapper(),new VideoSegmentMapper(),video,totals);
    static final RealtimeMonitorServiceImpl norm = new RealtimeMonitorServiceImpl();
    static final AlgorithmEventIngestServiceImpl ingest = new AlgorithmEventIngestServiceImpl(
        records, totals, (s,u)->100L, notes, drivers, users, new SmsSender(){
            public boolean supports(){return true;}
            public void sendRiskAlert(String phone,String name,String label,Integer score){smsCount++;}
        });
    static void check(String scenario, boolean ok) {
        if (!ok) throw new AssertionError(scenario);
        System.out.printf("R%02d\t%s\tPASS%n",++n,scenario);
    }
    static void denied(String scenario, Runnable action) {
        try { action.run(); }
        catch (IllegalArgumentException|IllegalStateException expected) {check(scenario,true);return;}
        throw new AssertionError(scenario);
    }
    static void user(long id, int role) {
        SysUser u = new SysUser(); u.setId(id); u.setRole(role); u.setStatus(1); u.setDeleted(0); users.insert(u);
    }
    static void record(long id, long tripId, int type, int level, int deleted) {
        ViolationRecord v = new ViolationRecord();
        v.setId(id); v.setSessionId(tripId); v.setViolationType(type); v.setDangerLevel(level);
        v.setDeleted(deleted); v.setStartTime(LocalDateTime.parse("2026-10-15T12:00:00"));
        v.setDurationSeconds(3); records.insert(v);
    }
    static boolean score(int count, String points) {
        return count==trip.getViolationCount() && trip.getSessionScore().compareTo(new BigDecimal(points))==0;
    }
    static void review(long id, int status, long operator) {
        ViolationAppealReviewRequest r = new ViolationAppealReviewRequest(); r.setStatus(status); r.setReason("test");
        service.reviewAppeal(id,r,operator);
    }
    static NormalizedInferenceEvent normalized(String category,String name,Object confidence) {
        Map<String,Object> item=new HashMap<>();
        item.put("category",category);item.put("type",name);item.put("label",name);
        item.put("level","严重");item.put("confidence",confidence);
        return norm.normalizeInferenceEvents(Map.of("violations",List.of(item))).stream().findFirst().orElse(null);
    }
    static void input(Object raw,int expected) {
        int actual=normalized("distraction","cell phone",raw).getConfidence();
        check("confidence "+raw+" -> "+actual+" -> "+ConfidenceScale.forStorage(actual),
            actual==expected && ConfidenceScale.forStorage(actual).compareTo(BigDecimal.valueOf(expected,2))==0);
    }
    static Map<String,Object> fatigue(String raw) {
        return Map.of("category","fatigue","type","perclos","label","PERCLOS",
                "level",raw,"status","轻微疲劳","confidence",0.95);
    }
    @SuppressWarnings("unchecked")
    static void fatigueCase(String raw, String label, int danger, String status) {
        var input=Map.<String,Object>of("violations",List.of(fatigue(raw)));
        var direct=norm.normalizeInferenceEvents(input);
        var response=norm.localResponse(new HashMap<>(input));
        var events=(List<NormalizedInferenceEvent>)response.get("normalizedEvents");
        var item=((List<Map<String,Object>>)response.get("violations")).get(0);
        var summary=(Map<String,Object>)response.get("violationSummary");
        String sound="/audio/fatigue_perclos_"+(danger>=3?"severe":"mild")+".mp3";
        check("fatigue "+raw+" -> "+label+" / "+danger, direct.size()==1 && events.size()==1
                && direct.get(0).getDangerLevel()==danger && label.equals(direct.get(0).getLevel())
                && events.get(0).getDangerLevel()==danger && label.equals(events.get(0).getLevel())
                && "perclos_high".equals(events.get(0).getEventCode()) && events.get(0).getConfidence()==95
                && label.equals(summary.get("overallLevel")) && Integer.valueOf(1).equals(summary.get("fatigueCount"))
                && Boolean.TRUE.equals(response.get("hasViolation")) && label.equals(item.get("level"))
                && status.equals(item.get("status")) && sound.equals(item.get("audioUrl")));
    }
    static void ignoredFatigue(String raw) {
        var response=norm.localResponse(new HashMap<>(Map.of("violations",List.of(fatigue(raw)))));
        var summary=(Map<?,?>)response.get("violationSummary");
        var item=(Map<?,?>)((List<?>)response.get("violations")).get(0);
        check("ignore "+(raw.isBlank()?"blank":raw)+" fatigue", List.of().equals(response.get("normalizedEvents"))
                && Boolean.FALSE.equals(response.get("hasViolation")) && !item.containsKey("audioUrl")
                && "正常".equals(summary.get("overallLevel")) && Integer.valueOf(0).equals(summary.get("fatigueCount")));
    }
    static void mixedFatigue(String raw, String other, int danger, String level) {
        var distraction=Map.of("category","distraction","type","cell phone","level",other);
        var events=norm.normalizeInferenceEvents(Map.of("violations",List.of(fatigue(raw),distraction)));
        check("same frame "+raw+" and "+other+" -> "+level+" / "+danger, events.size()==2
                && events.stream().allMatch(e->e.getDangerLevel()==danger && level.equals(e.getLevel())));
    }
    public static void main(String[] args) throws Exception {
        System.setOut(new java.io.PrintStream(System.out, true, java.nio.charset.StandardCharsets.UTF_8));
        System.out.println("ID\tScenario\tResult");
        user(1,1);user(2,2);user(3,3);user(4,2);user(5,3);
        DriverProfile p = new DriverProfile();p.setId(12L);p.setUserId(3L);p.setCreatedBy(2L);p.setDeleted(0);drivers.insert(p);
        trip.setId(100L); trip.setDriverId(12L); trip.setDeleted(0);
        trip.setStartTime(LocalDateTime.parse("2026-10-15T11:30:00"));sessions.insert(trip);
        record(11,100,1,3,0);record(12,100,4,2,0);record(13,100,1,4,1);record(14,200,1,4,0);
        totals.refresh(totals.lockSession(100L));
        check("active rows only, 2 events and 67.60",score(2,"67.60") && sessions.updates==1);
        check("current reads on trip and event rows",sessions.lastSql.equals("FOR UPDATE") && records.lastSql.equals("FOR UPDATE"));
        ViolationAppealRequest apply = new ViolationAppealRequest();apply.setReason("review please");
        denied("other driver cannot appeal",()->service.submitAppeal(12L,apply,5L));
        service.submitAppeal(12L,apply,3L);
        var item=service.toVO(records.selectById(12L));
        check("VIO-12 links pending appeal 700", "VIO-12".equals(item.getId()) && item.getAppealId()==700L
                && "pending_cancellation".equals(item.getStatus()) && "未绑定车辆".equals(item.getPlate()));
        denied("duplicate submission",()->service.submitAppeal(12L,apply,3L));
        denied("delete while pending",()->service.delete(12L,2L));
        denied("violation number cannot replace appeal number",()->review(12,1,2));
        denied("driver cannot review",()->review(700,1,3));
        denied("manager from another fleet cannot review",()->review(700,1,4));
        denied("invalid review status",()->review(700,0,2));
        review(700,2,2);
        check("reject retains violation and score 67.60, archive reviewer", score(2,"67.60")
                && appeals.selectById(700L).getAppealStatus()==2 && appeals.selectById(700L).getReviewBy()==2L
                && appeals.selectById(700L).getDeleted()==0 && service.toVO(records.selectById(12L)).getAppealId()==null);
        service.submitAppeal(12L,apply,3L);
        denied("old appeal cannot decide a newer application",()->review(700,1,2));
        review(701,1,2);
        check("approve appeal 701, 1 event and 78.40",score(1,"78.40") && records.selectById(12L).getDeleted()==1
                && appeals.selectById(701L).getAppealStatus()==1 && sessions.updates==2);
        denied("duplicate review",()->review(701,2,2));
        denied("driver cannot remove a violation",()->service.delete(11L,3L));
        service.delete(11L,1L);
        check("remove last violation, score 100.00",score(0,"100"));
        ViolationCreateRequest create=new ViolationCreateRequest();create.setTripId("TRIP-100100");
        create.setStartTime("2026-10-15T12:10");create.setViolationType(3);create.setDangerLevel(2);create.setConfidence(1);
        denied("driver cannot create manual entry",()->service.create(create,3L));
        service.create(create,2L);
        check("manual entry, 1 event and 90.55, 1 percent stored as 0.01",score(1,"90.55")
                && records.selectById(704L).getConfidence().compareTo(new BigDecimal("0.01"))==0);
        service.submitAppeal(704L,apply,3L);review(702,1,1);
        check("super admin decision, 0 events and 100.00",score(0,"100"));
        input(0,0);input(0.01,1);input(0.955,96);input(1.0,100);input(83,83);input("0.876",88);
        input(null,93);input("NaN",93);
        denied("out of range percentage",()->ConfidenceScale.forStorage(101));
        check("emotion labels", normalized("emotion","surprise",0.9).getEventCode().equals("excited_emotion")
                && normalized("emotion","fear",0.8).getEventCode().equals("negative_emotion"));
        check("unknown object is not drinking",normalized("distraction","unknown",0.8)==null);
        var request=new AlgorithmEventIngestRequest();request.setSessionId("session-id");request.setTimestamp(1792067200000L);
        request.setEventCode("perclos_high");request.setDangerLevel(3);
        request.setConfidence(normalized("fatigue","perclos",0.95).getConfidence());
        UserContextHolder.set(users.selectById(5L));
        denied("other driver cannot ingest",()->ingest.ingest(request));
        UserContextHolder.set(users.selectById(3L));
        Long vio=(Long)ingest.ingest(request).get("violationId");
        check("inference 0.95, 1 event and 78.40",score(1,"78.40") && service.toVO(records.selectById(vio)).getConfidence()==95);
        ingest.ingest(request);
        check("2 events, 56.80, system notice queued without SMS before commit",score(2,"56.80")
                && smsCount==0 && notes.selectById(700L).getPublisherId()==null);
        TransactionSynchronizationManager.queued.afterCommit();
        check("simulated afterCommit dispatches exactly once",smsCount==1);
        DrivingSession stale=new DrivingSession();stale.setId(trip.getId());
        totals.close(stale,trip.getStartTime().plusHours(1),0,true);
        check("fresh heartbeat prevents stale cleanup",trip.getEndTime()==null);
        totals.close(trip,trip.getStartTime().plusHours(1),0,false);
        check("closing recalculates active records",score(2,"56.80") && trip.getDurationSeconds()==3600);
        denied("closed trip blocks late ingest",()->ingest.ingest(request));
        UserContextHolder.clear();
        check("transaction annotations", Arrays.stream(ViolationManageServiceImpl.class.getDeclaredMethods())
                .filter(m->Set.of("create","delete","submitAppeal","reviewAppeal").contains(m.getName()))
                .filter(m->m.isAnnotationPresent(Transactional.class)).count()==4);
        fatigueCase("预警","轻度",1,"轻微疲劳");
        fatigueCase("轻度疲劳","轻度",1,"轻微疲劳");
        fatigueCase("疲劳","中度",2,"疲劳");
        fatigueCase("严重疲劳","严重",3,"严重疲劳");
        ignoredFatigue("正常");
        ignoredFatigue("观察中");
        ignoredFatigue("  ");
        mixedFatigue("预警","轻度",2,"中度");
        mixedFatigue("严重疲劳","严重",4,"极度严重");
        fatigueCase("极度严重","极度严重",4,"严重疲劳");
        if (n != 48) throw new AssertionError("Expected R01 through R48");
    }
}
