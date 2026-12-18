package com.jianwei.supervision.service;

public interface SmsSender {
    boolean supports();

    void sendRiskAlert(String phoneNumber, String driverName, String violationLabel, Integer score);
}
