package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jianwei.supervision.dto.auth.AdminApplyRequest;
import com.jianwei.supervision.dto.auth.LoginRequest;
import com.jianwei.supervision.entity.AdminRegisterApply;
import com.jianwei.supervision.entity.SysUser;
import com.jianwei.supervision.mapper.AdminRegisterApplyMapper;
import com.jianwei.supervision.mapper.SysUserMapper;
import com.jianwei.supervision.service.AuthService;
import com.jianwei.supervision.service.MailNotifyService;
import com.jianwei.supervision.vo.auth.AdminApplyResponse;
import com.jianwei.supervision.vo.auth.LoginResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.UUID;

@Service
public class AuthServiceImpl implements AuthService {

    private final SysUserMapper sysUserMapper;
    private final AdminRegisterApplyMapper adminRegisterApplyMapper;
    private final PasswordEncoder passwordEncoder;
    private final MailNotifyService mailNotifyService;

    public AuthServiceImpl(SysUserMapper sysUserMapper,
                           AdminRegisterApplyMapper adminRegisterApplyMapper,
                           PasswordEncoder passwordEncoder,
                           MailNotifyService mailNotifyService) {
        this.sysUserMapper = sysUserMapper;
        this.adminRegisterApplyMapper = adminRegisterApplyMapper;
        this.passwordEncoder = passwordEncoder;
        this.mailNotifyService = mailNotifyService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginResponse login(LoginRequest request, String clientIp) {
        SysUser user = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getEmail, request.getEmail())
                .eq(SysUser::getDeleted, 0)
                .last("limit 1"));

        if (user == null) {
            throw new IllegalArgumentException("邮箱或密码错误");
        }
        if (!user.isEnabledUser()) {
            throw new IllegalStateException("当前账号已被禁用，请联系管理员");
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("邮箱或密码错误");
        }

        user.setLastLoginIp(clientIp);
        user.setLastLoginTime(LocalDateTime.now());
        sysUserMapper.updateById(user);

        LoginResponse.UserInfo userInfo = new LoginResponse.UserInfo();
        userInfo.setId(user.getId());
        userInfo.setUsername(user.getUsername());
        userInfo.setRealName(user.getRealName());
        userInfo.setEmail(user.getEmail());
        userInfo.setRole(user.getRole());
        userInfo.setAvatarUrl(user.getAvatarUrl());

        LoginResponse response = new LoginResponse();
        response.setToken("Bearer " + UUID.randomUUID());
        response.setUserInfo(userInfo);
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminApplyResponse submitAdminApply(AdminApplyRequest request) {
        boolean emailUsed = existsUserByEmail(request.getEmail()) || existsPendingApplyByEmail(request.getEmail());
        if (emailUsed) {
            throw new IllegalArgumentException("该邮箱已存在账号或待审核申请，请勿重复提交");
        }

        String finalUsername = buildUsername(request);
        if (existsUserByUsername(finalUsername) || existsPendingApplyByUsername(finalUsername)) {
            throw new IllegalArgumentException("申请账号已存在，请更换后重试");
        }

        String storedPurpose = buildPurpose(request);
        AdminRegisterApply apply = new AdminRegisterApply();
        apply.setEmail(request.getEmail());
        apply.setUsername(finalUsername);
        apply.setPassword(passwordEncoder.encode(resolvePassword(request)));
        apply.setPurpose(storedPurpose);
        apply.setVerifyCode(request.getVerifyCode());
        apply.setApplyStatus(0);
        apply.setDeleted(0);
        adminRegisterApplyMapper.insert(apply);

        mailNotifyService.sendApplyNotification(request, finalUsername, apply.getId(), storedPurpose);

        AdminApplyResponse response = new AdminApplyResponse();
        response.setApplyId(apply.getId());
        response.setStatus("PENDING");
        response.setMessage("申请已提交，我们将在24小时内与您联系");
        response.setSuggestedUsername(finalUsername);
        return response;
    }

    private boolean existsUserByEmail(String email) {
        return sysUserMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getEmail, email)
                .eq(SysUser::getDeleted, 0)) > 0;
    }

    private boolean existsPendingApplyByEmail(String email) {
        return adminRegisterApplyMapper.selectCount(new LambdaQueryWrapper<AdminRegisterApply>()
                .eq(AdminRegisterApply::getEmail, email)
                .eq(AdminRegisterApply::getDeleted, 0)
                .in(AdminRegisterApply::getApplyStatus, 0, 1)) > 0;
    }

    private boolean existsUserByUsername(String username) {
        return sysUserMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username)
                .eq(SysUser::getDeleted, 0)) > 0;
    }

    private boolean existsPendingApplyByUsername(String username) {
        return adminRegisterApplyMapper.selectCount(new LambdaQueryWrapper<AdminRegisterApply>()
                .eq(AdminRegisterApply::getUsername, username)
                .eq(AdminRegisterApply::getDeleted, 0)
                .in(AdminRegisterApply::getApplyStatus, 0, 1)) > 0;
    }

    private String buildUsername(AdminApplyRequest request) {
        if (StringUtils.hasText(request.getUsername())) {
            return request.getUsername().trim();
        }
        String emailPrefix = request.getEmail().split("@")[0];
        return (emailPrefix + ".admin").toLowerCase(Locale.ROOT);
    }

    private String resolvePassword(AdminApplyRequest request) {
        if (StringUtils.hasText(request.getPassword())) {
            return request.getPassword().trim();
        }
        String contact = request.getContactName().trim();
        int atIndex = request.getEmail().indexOf('@');
        int suffixEnd = atIndex > 0 ? atIndex : request.getEmail().length();
        String suffix = request.getEmail().substring(0, Math.min(3, suffixEnd));
        return contact + "@" + suffix + "123";
    }

    private String buildPurpose(AdminApplyRequest request) {
        String company = StringUtils.hasText(request.getCompanyName()) ? request.getCompanyName().trim() : "未填写企业";
        return "联系人：" + request.getContactName().trim()
                + "；企业：" + company
                + "；需求：" + request.getPurpose().trim();
    }
}
