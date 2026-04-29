package com.jianwei.supervision.vo.driver;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DriverViolationVO {
    private String id;
    private String time;
    private String type;
    private String riskLevel;
}
