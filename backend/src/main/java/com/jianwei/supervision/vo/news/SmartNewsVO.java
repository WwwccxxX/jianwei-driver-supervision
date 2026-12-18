package com.jianwei.supervision.vo.news;

import lombok.Data;

import java.util.List;

@Data
public class SmartNewsVO {
    private String mode;
    private String summary;
    private String detail;
    private String answer;
    private String resolvedQuery;
    private Boolean triggeredByDefaultInput;
    private List<SmartNewsLinkVO> links;
}
