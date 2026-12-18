package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jianwei.supervision.dto.auth.AdminApplyRequest;
import com.jianwei.supervision.dto.auth.LoginRequest;
import com.jianwei.supervision.dto.auth.ReviewAdminApplyRequest;
import com.jianwei.supervision.dto.auth.SendVerifyCodeRequest;
import com.jianwei.supervision.dto.auth.UpdateCurrentUserRequest;
import com.jianwei.supervision.dto.auth.ChangePasswordRequest;
import com.jianwei.supervision.entity.AdminRegisterApply;
import com.jianwei.supervision.entity.SysUser;
import com.jianwei.supervision.mapper.AdminRegisterApplyMapper;
import com.jianwei.supervision.mapper.SysUserMapper;
import com.jianwei.supervision.service.AuthService;
import com.jianwei.supervision.service.MailNotifyService;
import com.jianwei.supervision.config.JwtTokenProvider;
import com.jianwei.supervision.vo.auth.AdminApplyListItemVO;
import com.jianwei.supervision.vo.auth.AdminApplyResponse;
import com.jianwei.supervision.vo.auth.CurrentUserResponse;
import com.jianwei.supervision.vo.auth.LoginResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthServiceImpl implements AuthService {

    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String APPLY_VERIFY_CODE_PREFIX = "auth:apply:verify-code:";
    private static final long VERIFY_CODE_EXPIRE_MINUTES = 5;
    private static final Map<String, VerifyCodeEntry> VERIFY_CODE_CACHE = new ConcurrentHashMap<>();
    private final SysUserMapper sysUserMapper;
    private final AdminRegisterApplyMapper adminRegisterApplyMapper;
    private final PasswordEncoder passwordEncoder;
    private final MailNotifyService mailNotifyService;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthServiceImpl(SysUserMapper sysUserMapper,
                           AdminRegisterApplyMapper adminRegisterApplyMapper,
                           PasswordEncoder passwordEncoder,
                           MailNotifyService mailNotifyService,
                           JwtTokenProvider jwtTokenProvider) {
        this.sysUserMapper = sysUserMapper;
        this.adminRegisterApplyMapper = adminRegisterApplyMapper;
        this.passwordEncoder = passwordEncoder;
        this.mailNotifyService = mailNotifyService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginResponse login(LoginRequest request, String clientIp) {
        String account = request.getAccount().trim();
        SysUser user = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .and(wrapper -> wrapper.eq(SysUser::getEmail, account)
                        .or().eq(SysUser::getUsername, account)
                        .or().eq(SysUser::getPhone, account))
                .eq(SysUser::getDeleted, 0)
                .last("limit 1"));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new IllegalArgumentException("账号/邮箱或密码错误");
        }
        if (!user.isEnabledUser()) {
            throw new IllegalStateException("当前账号已被禁用，请联系管理员");
        }
        user.setLastLoginIp(clientIp);
        user.setLastLoginTime(LocalDateTime.now());
        user.setIsOnline(1);
        sysUserMapper.updateById(user);

        LoginResponse.UserInfo userInfo = new LoginResponse.UserInfo();
        userInfo.setId(user.getId());
        userInfo.setUsername(user.getUsername());
        userInfo.setRealName(user.getRealName());
        userInfo.setEmail(user.getEmail());
        userInfo.setPhone(user.getPhone());
        userInfo.setRole(user.getRole());
        userInfo.setAvatarUrl(user.getAvatarUrl());
        userInfo.setIsOnline(Integer.valueOf(1).equals(user.getIsOnline()));

        LoginResponse response = new LoginResponse();
        response.setToken(jwtTokenProvider.createToken(user.getId(), user.getUsername(), user.getRole()));
        response.setUserInfo(userInfo);
        return response;
    }

    @Override
    public void sendApplyVerifyCode(SendVerifyCodeRequest request) {
        String email = normalizeEmail(request.getEmail());
        if (existsUserByEmail(email) || existsPendingApplyByEmail(email)) {
            throw new IllegalArgumentException("该邮箱已存在账号或待审核申请，请勿重复发送");
        }
        String verifyCode = buildVerifyCode();
        VERIFY_CODE_CACHE.put(buildVerifyCodeKey(email), new VerifyCodeEntry(verifyCode, LocalDateTime.now().plusMinutes(VERIFY_CODE_EXPIRE_MINUTES)));
        mailNotifyService.sendApplyVerifyCode(email, verifyCode);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminApplyResponse submitAdminApply(AdminApplyRequest request) {
        String email = normalizeEmail(request.getEmail());
        if (existsUserByEmail(email) || existsPendingApplyByEmail(email)) {
            throw new IllegalArgumentException("该邮箱已存在账号或待审核申请，请勿重复提交");
        }
        validateVerifyCode(email, request.getVerifyCode());
        String finalUsername = buildUsername(request);
        if (existsUserByUsername(finalUsername) || existsPendingApplyByUsername(finalUsername)) {
            throw new IllegalArgumentException("申请账号已存在，请更换后重试");
        }
        String storedPurpose = buildPurpose(request);
        AdminRegisterApply apply = new AdminRegisterApply();
        apply.setContactName(request.getContactName().trim());
        apply.setCompanyName(StringUtils.hasText(request.getCompanyName()) ? request.getCompanyName().trim() : null);
        apply.setEmail(email);
        apply.setUsername(finalUsername);
        apply.setPassword(passwordEncoder.encode(resolvePassword(request)));
        apply.setPurpose(request.getPurpose().trim());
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

    @Override
    public CurrentUserResponse currentUser(Long userId) {
        SysUser user = getUser(userId);
        CurrentUserResponse response = new CurrentUserResponse();
        response.setId(user.getId());
        response.setUsername(user.getUsername());
        response.setRealName(user.getRealName());
        response.setEmail(user.getEmail());
        response.setPhone(user.getPhone());
        response.setRole(user.getRole());
        response.setAvatarUrl(user.getAvatarUrl());
        response.setIsOnline(Integer.valueOf(1).equals(user.getIsOnline()));
        return response;
    }

    @Override
    public void updateCurrentUser(Long userId, UpdateCurrentUserRequest request) {
        SysUser user = getUser(userId);
        user.setRealName(request.getRealName());
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setAvatarUrl(request.getAvatarUrl());
        sysUserMapper.updateById(user);
    }

    @Override
    public void changePassword(Long userId, ChangePasswordRequest request) {
        SysUser user = getUser(userId);
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new IllegalArgumentException("原密码错误");
        }
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        sysUserMapper.updateById(user);
    }

    @Override
    public void logout(Long userId) {
        SysUser user = getUser(userId);
        user.setIsOnline(0);
        sysUserMapper.updateById(user);
    }

    @Override
    public List<AdminApplyListItemVO> listApplies(Integer status, Long operatorId) {
        ensureSuperAdmin(operatorId);
        return adminRegisterApplyMapper.selectList(new LambdaQueryWrapper<AdminRegisterApply>()
                        .eq(AdminRegisterApply::getDeleted, 0)
                        .eq(status != null, AdminRegisterApply::getApplyStatus, status)
                        .orderByDesc(AdminRegisterApply::getId))
                .stream()
                .map(this::toApplyVO)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reviewApply(Long id, ReviewAdminApplyRequest request, Long operatorId) {
        SysUser reviewer = ensureSuperAdmin(operatorId);
        AdminRegisterApply apply = adminRegisterApplyMapper.selectById(id);
        if (apply == null || Integer.valueOf(1).equals(apply.getDeleted())) {
            throw new IllegalArgumentException("申请记录不存在");
        }
        if (!Integer.valueOf(0).equals(apply.getApplyStatus())) {
            throw new IllegalStateException("该申请已审核，请勿重复操作");
        }
        apply.setApplyStatus(request.getStatus());
        apply.setReviewBy(reviewer.getId());
        apply.setReviewReason(request.getReason());
        apply.setReviewTime(LocalDateTime.now());
        adminRegisterApplyMapper.updateById(apply);

        if (Integer.valueOf(1).equals(request.getStatus()) && !existsUserByUsername(apply.getUsername())) {
            SysUser user = new SysUser();
            user.setUsername(apply.getUsername());
            user.setPassword(apply.getPassword());
            user.setRole(2);
            user.setRealName(apply.getContactName());
            user.setEmail(apply.getEmail());
            user.setStatus(1);
            user.setIsOnline(0);
            user.setDeleted(0);
            sysUserMapper.insert(user);
        }
        mailNotifyService.sendApplyReviewResult(apply, reviewer, Integer.valueOf(1).equals(request.getStatus()));
    }

    private SysUser getUser(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) {
            throw new IllegalArgumentException("用户不存在");
        }
        return user;
    }

    private SysUser ensureSuperAdmin(Long userId) {
        SysUser user = getUser(userId);
        if (!Integer.valueOf(1).equals(user.getRole())) {
            throw new IllegalStateException("仅超级管理员可执行该操作");
        }
        return user;
    }

    private AdminApplyListItemVO toApplyVO(AdminRegisterApply apply) {
        AdminApplyListItemVO vo = new AdminApplyListItemVO();
        vo.setId(apply.getId());
        vo.setContactName(apply.getContactName());
        vo.setCompanyName(apply.getCompanyName());
        vo.setEmail(apply.getEmail());
        vo.setUsername(apply.getUsername());
        vo.setPurpose(apply.getPurpose());
        vo.setApplyStatus(apply.getApplyStatus());
        vo.setReviewReason(apply.getReviewReason());
        vo.setCreateTime(apply.getCreateTime() == null ? null : apply.getCreateTime().format(DTF));
        return vo;
    }

    private boolean existsUserByEmail(String email) {
        return sysUserMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getEmail, email).eq(SysUser::getDeleted, 0)) > 0;
    }

    private boolean existsPendingApplyByEmail(String email) {
        return adminRegisterApplyMapper.selectCount(new LambdaQueryWrapper<AdminRegisterApply>().eq(AdminRegisterApply::getEmail, email).eq(AdminRegisterApply::getDeleted, 0).in(AdminRegisterApply::getApplyStatus, 0, 1)) > 0;
    }

    private boolean existsUserByUsername(String username) {
        return sysUserMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username).eq(SysUser::getDeleted, 0)) > 0;
    }

    private boolean existsPendingApplyByUsername(String username) {
        return adminRegisterApplyMapper.selectCount(new LambdaQueryWrapper<AdminRegisterApply>().eq(AdminRegisterApply::getUsername, username).eq(AdminRegisterApply::getDeleted, 0).in(AdminRegisterApply::getApplyStatus, 0, 1)) > 0;
    }

    private String buildUsername(AdminApplyRequest request) {
        if (StringUtils.hasText(request.getUsername())) return request.getUsername().trim();
        return (normalizeEmail(request.getEmail()).split("@")[0] + ".admin").toLowerCase(Locale.ROOT);
    }

    private void validateVerifyCode(String email, String verifyCode) {
        String normalizedEmail = normalizeEmail(email);
        if (!StringUtils.hasText(verifyCode)) {
            throw new IllegalArgumentException("请输入邮箱验证码");
        }
        VerifyCodeEntry cachedEntry = VERIFY_CODE_CACHE.get(buildVerifyCodeKey(normalizedEmail));
        if (cachedEntry == null || cachedEntry.isExpired() || !verifyCode.trim().equals(cachedEntry.code())) {
            VERIFY_CODE_CACHE.remove(buildVerifyCodeKey(normalizedEmail));
            throw new IllegalArgumentException("验证码错误或已过期");
        }
        VERIFY_CODE_CACHE.remove(buildVerifyCodeKey(normalizedEmail));
    }

    private String buildVerifyCode() {
        return String.format("%06d", (int) (Math.random() * 1000000));
    }

    private String buildVerifyCodeKey(String email) {
        return APPLY_VERIFY_CODE_PREFIX + email.toLowerCase(Locale.ROOT);
    }

    private String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private String resolvePassword(AdminApplyRequest request) {
        if (StringUtils.hasText(request.getPassword())) return request.getPassword().trim();
        String contact = request.getContactName().trim();
        int atIndex = request.getEmail().indexOf('@');
        int suffixEnd = atIndex > 0 ? atIndex : request.getEmail().length();
        String suffix = request.getEmail().substring(0, Math.min(3, suffixEnd));
        return contact + "@" + suffix + "123";
    }

    private String buildPurpose(AdminApplyRequest request) {
        String company = StringUtils.hasText(request.getCompanyName()) ? request.getCompanyName().trim() : "未填写企业";
        return "联系人：" + request.getContactName().trim() + "；企业：" + company + "；需求：" + request.getPurpose().trim();
    }

    private record VerifyCodeEntry(String code, LocalDateTime expiresAt) {
        private boolean isExpired() {
            return expiresAt == null || expiresAt.isBefore(LocalDateTime.now());
        }
    }
}
