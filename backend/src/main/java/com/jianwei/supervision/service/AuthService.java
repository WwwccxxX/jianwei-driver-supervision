package com.jianwei.supervision.service;

import com.jianwei.supervision.dto.auth.AdminApplyRequest;
import com.jianwei.supervision.dto.auth.LoginRequest;
import com.jianwei.supervision.vo.auth.AdminApplyResponse;
import com.jianwei.supervision.vo.auth.LoginResponse;

public interface AuthService {

    LoginResponse login(LoginRequest request, String clientIp);

    AdminApplyResponse submitAdminApply(AdminApplyRequest request);
}
