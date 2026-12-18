package com.jianwei.supervision.service.impl;

import com.jianwei.supervision.config.MailNotifyProperties;
import com.jianwei.supervision.dto.auth.AdminApplyRequest;
import com.jianwei.supervision.entity.AdminRegisterApply;
import com.jianwei.supervision.entity.SysUser;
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
    public void sendApplyVerifyCode(String email, String verifyCode) {
        if (!StringUtils.hasText(mailNotifyProperties.getFrom())) {
            throw new IllegalStateException("邮件发件人未配置");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailNotifyProperties.getFrom());
        message.setTo(email);
        message.setSubject("【见微】管理员申请验证码");
        message.setText("您的验证码为：" + verifyCode + "\n\n5 分钟内有效，请勿泄露给他人。");
        javaMailSender.send(message);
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

    @Override
    public void sendApplyReviewResult(AdminRegisterApply apply, SysUser reviewer, boolean approved) {
        if (!StringUtils.hasText(apply.getEmail())) {
            return;
        }
        if (!StringUtils.hasText(mailNotifyProperties.getFrom())) {
            throw new IllegalStateException("邮件发件人未配置");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(mailNotifyProperties.getFrom());
        message.setTo(apply.getEmail());
        message.setSubject("【见微】管理员申请审核结果通知");
        message.setText(buildReviewResultContent(apply, reviewer, approved));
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

    private String buildReviewResultContent(AdminRegisterApply apply, SysUser reviewer, boolean approved) {
        String reviewerName = reviewer == null ? "系统管理员" : defaultText(reviewer.getRealName());
        String reason = defaultText(apply.getReviewReason());
        if (approved) {
            return "您好，您的管理员申请已经审核通过。\n\n"
                    + "申请账号：" + defaultText(apply.getUsername()) + "\n"
                    + "申请邮箱：" + defaultText(apply.getEmail()) + "\n"
                    + "审核人：" + reviewerName + "\n"
                    + "审核意见：" + reason + "\n\n"
                    + "您现在可以使用申请时设置的密码登录系统。";
        }
        return "您好，您的管理员申请未通过审核。\n\n"
                + "申请账号：" + defaultText(apply.getUsername()) + "\n"
                + "申请邮箱：" + defaultText(apply.getEmail()) + "\n"
                + "审核人：" + reviewerName + "\n"
                + "未通过原因：" + reason + "\n\n"
                + "如需继续申请，请根据审核意见修改后重新提交。";
    }

    private String defaultText(String value) {
        return StringUtils.hasText(value) ? value : "未填写";
    }
}
