package com.jianwei.supervision.service;

import com.jianwei.supervision.dto.auth.AdminApplyRequest;
import com.jianwei.supervision.dto.auth.LoginRequest;
import com.jianwei.supervision.dto.auth.ReviewAdminApplyRequest;
import com.jianwei.supervision.dto.auth.SendVerifyCodeRequest;
import com.jianwei.supervision.dto.auth.UpdateCurrentUserRequest;
import com.jianwei.supervision.dto.auth.ChangePasswordRequest;
import com.jianwei.supervision.vo.auth.AdminApplyListItemVO;
import com.jianwei.supervision.vo.auth.AdminApplyResponse;
import com.jianwei.supervision.vo.auth.CurrentUserResponse;
import com.jianwei.supervision.vo.auth.LoginResponse;

import java.util.List;

public interface AuthService {

    LoginResponse login(LoginRequest request, String clientIp);

    void sendApplyVerifyCode(SendVerifyCodeRequest request);

    AdminApplyResponse submitAdminApply(AdminApplyRequest request);

    CurrentUserResponse currentUser(Long userId);

    void updateCurrentUser(Long userId, UpdateCurrentUserRequest request);

    void changePassword(Long userId, ChangePasswordRequest request);

    void logout(Long userId);

    List<AdminApplyListItemVO> listApplies(Integer status, Long operatorId);

    void reviewApply(Long id, ReviewAdminApplyRequest request, Long operatorId);
}
