package com.jianwei.supervision.service.impl;

import com.jianwei.supervision.config.MailNotifyProperties;
import com.jianwei.supervision.dto.auth.AdminApplyRequest;
import com.jianwei.supervision.service.MailNotifyService;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class MailNotifyServiceImpl implements MailNotifyService {

    private final JavaMailSender javaMailSender;
    private final MailNotifyProperties mailNotifyProperties;

    public MailNotifyServiceImpl(JavaMailSender javaMailSender, MailNotifyProperties mailNotifyProperties) {
        this.javaMailSender = javaMailSender;
        this.mailNotifyProperties = mailNotifyProperties;
    }

    @Override
    public void sendApplyNotification(AdminApplyRequest request, String finalUsername, Long applyId, String purposeSummary) {
        if (!StringUtils.hasText(mailNotifyProperties.getNotifyTo())) {
            return;
        }
        if (!StringUtils.hasText(mailNotifyProperties.getFrom())) {
            throw new IllegalStateException("邮件发件人未配置");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailNotifyProperties.getFrom());
        message.setTo(mailNotifyProperties.getNotifyTo());
        message.setSubject("【见微】新的管理员申请通知 #" + applyId);
        message.setText(buildMailContent(request, finalUsername, applyId, purposeSummary));
        javaMailSender.send(message);
    }

    private String buildMailContent(AdminApplyRequest request, String finalUsername, Long applyId, String purposeSummary) {
        return "收到新的管理员申请。\n\n"
                + "申请ID：" + applyId + "\n"
                + "联系人：" + request.getContactName() + "\n"
                + "企业名称：" + defaultText(request.getCompanyName()) + "\n"
                + "申请邮箱：" + request.getEmail() + "\n"
                + "申请账号：" + finalUsername + "\n"
                + "验证码：" + defaultText(request.getVerifyCode()) + "\n"
                + "需求说明：" + request.getPurpose() + "\n"
                + "数据库存储摘要：" + purposeSummary + "\n";
    }

    private String defaultText(String value) {
        return StringUtils.hasText(value) ? value : "未填写";
    }
}
