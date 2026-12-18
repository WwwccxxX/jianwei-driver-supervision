package com.jianwei.supervision.vo.violation;

import lombok.Data;

@Data
public class ViolationClipExportVO {
    private Long violationId;
    private String clipUrl;
    private String fileName;
    private Integer clipDurationSeconds;
}
