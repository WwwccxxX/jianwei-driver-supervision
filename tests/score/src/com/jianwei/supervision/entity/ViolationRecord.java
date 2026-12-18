package com.jianwei.supervision.entity;

// Stand-in exposing exactly the two getters used by the original calculator.
public record ViolationRecord(Integer violationType, Integer dangerLevel) {
    public Integer getViolationType() { return violationType; }
    public Integer getDangerLevel() { return dangerLevel; }
}
