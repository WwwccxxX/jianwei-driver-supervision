package com.jianwei.supervision.vo.report;

import lombok.Data;

import java.util.List;

@Data
public class SecurityReportOverviewVO {
    private Integer published;
    private Integer unread;
    private List<DriverRiskItemVO> unreadDrivers;

    @Data
    public static class DriverRiskItemVO {
        private String id;
        private String name;
        private String time;
        private String risk;
        private String avatar;
    }
}
