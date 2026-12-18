package com.jianwei.supervision.dto.news;

import lombok.Data;

@Data
public class SmartNewsStreamRequest {
    private String query;
    private String sessionId;
}
