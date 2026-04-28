package com.jianwei.supervision.controller;

import com.jianwei.supervision.common.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/docs")
public class ApiOutlineController {

    @GetMapping("/auth-outline")
    public ApiResponse<Map<String, Object>> authOutline() {
        return ApiResponse.success(Map.of(
                "module", "登录与申请",
                "endpoints", List.of(
                        Map.of(
                                "name", "管理员/系统用户登录",
                                "method", "POST",
                                "path", "/api/auth/login",
                                "request", Map.of(
                                        "email", "string，必填，登录邮箱",
                                        "password", "string，必填，登录密码"
                                ),
                                "response", Map.of(
                                        "token", "string，模拟令牌",
                                        "userInfo", "object，用户基础信息"
                                )
                        ),
                        Map.of(
                                "name", "提交申请",
                                "method", "POST",
                                "path", "/api/auth/apply",
                                "request", Map.of(
                                        "contactName", "string，必填，对应页面姓名",
                                        "companyName", "string，可选，对应页面企业名称",
                                        "email", "string，必填，对应页面联系方式",
                                        "purpose", "string，必填，对应页面需求简述",
                                        "username", "string，可选，若不传则自动生成",
                                        "password", "string，可选，若不传则自动生成初始密码",
                                        "verifyCode", "string，可选，预留邮箱验证码"
                                ),
                                "response", Map.of(
                                        "applyId", "number，申请记录ID",
                                        "status", "string，PENDING",
                                        "message", "string，提交结果说明",
                                        "suggestedUsername", "string，最终申请账号"
                                )
                        )
                )
        ));
    }
}
