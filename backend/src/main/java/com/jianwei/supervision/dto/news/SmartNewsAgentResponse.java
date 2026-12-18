package com.jianwei.supervision.dto.news;

import lombok.Data;

@Data
public class SmartNewsAgentResponse {
    private String answer;
    private String answerDetail;
    private String summary;
    private String newsList;
    private String rawReplyContent;
}
