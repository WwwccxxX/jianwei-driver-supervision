package com.jianwei.supervision.service;

import com.jianwei.supervision.dto.auth.AdminApplyRequest;

public interface MailNotifyService {

    void sendApplyVerifyCode(String email, String verifyCode);

    void sendApplyNotification(AdminApplyRequest request, String finalUsername, Long applyId, String purposeSummary);
}
