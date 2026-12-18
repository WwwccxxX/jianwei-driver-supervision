package com.jianwei.supervision.vo.violation;

import lombok.Data;

import java.util.List;

@Data
public class ViolationStatsVO {
    private Integer day;
    private Integer month;
    private Integer year;
    private Integer pending;
    private List<ViolationRankingItemVO> ranking;

    @Data
    public static class ViolationRankingItemVO {
        private String name;
        private Integer count;
    }
}
