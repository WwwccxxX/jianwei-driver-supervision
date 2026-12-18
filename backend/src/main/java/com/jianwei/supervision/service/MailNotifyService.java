package com.jianwei.supervision.service;

import com.jianwei.supervision.dto.auth.AdminApplyRequest;
import com.jianwei.supervision.entity.AdminRegisterApply;
import com.jianwei.supervision.entity.SysUser;

public interface MailNotifyService {

    void sendApplyVerifyCode(String email, String verifyCode);

    void sendApplyNotification(AdminApplyRequest request, String finalUsername, Long applyId, String purposeSummary);

    void sendApplyReviewResult(AdminRegisterApply apply, SysUser reviewer, boolean approved);
}
