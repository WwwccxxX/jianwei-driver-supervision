# 登录与申请接口文档

## 1. 概述

本文档对应当前项目中的两个核心接口：

- 登录接口：`POST /api/auth/login`
- 申请接口：`POST /api/auth/apply`

对应页面：

- 登录页：`src/views/Login.vue`
- 申请页：`src/views/Landing.vue` 的 `#apply` 区域

后端核心实现位置：

- 控制器：`backend/src/main/java/com/jianwei/supervision/controller/AuthController.java`
- 业务层：`backend/src/main/java/com/jianwei/supervision/service/impl/AuthServiceImpl.java`
- 邮件通知：`backend/src/main/java/com/jianwei/supervision/service/impl/MailNotifyServiceImpl.java`
- 数据实体：`backend/src/main/java/com/jianwei/supervision/entity/SysUser.java`
- 数据实体：`backend/src/main/java/com/jianwei/supervision/entity/AdminRegisterApply.java`
- Mapper：`backend/src/main/java/com/jianwei/supervision/mapper/SysUserMapper.java`
- Mapper：`backend/src/main/java/com/jianwei/supervision/mapper/AdminRegisterApplyMapper.java`

---

## 2. 统一响应格式

所有接口统一返回：

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

失败时示例：

```json
{
  "code": 400,
  "message": "邮箱或密码错误",
  "data": null
}
```

---

## 3. 登录接口

### 3.1 接口信息

- 路径：`POST /api/auth/login`
- 说明：管理员或系统用户通过邮箱和密码登录
- Content-Type：`application/json`

### 3.2 请求参数

| 字段 | 类型 | 必填 | 说明 |
|---|---|---:|---|
| email | string | 是 | 登录邮箱 |
| password | string | 是 | 登录密码 |

### 3.3 请求示例

```json
{
  "email": "admin@example.com",
  "password": "123456"
}
```

### 3.4 成功返回示例

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "token": "Bearer 1fdf6f7d-7b8d-4d79-88b0-2c7c1fa83d97",
    "userInfo": {
      "id": 1,
      "username": "admin",
      "realName": "系统管理员",
      "email": "admin@example.com",
      "role": 2,
      "avatarUrl": null
    }
  }
}
```

### 3.5 失败返回示例

```json
{
  "code": 400,
  "message": "邮箱或密码错误",
  "data": null
}
```

### 3.6 登录流程

1. 前端从登录页提交 `email` 和 `password`
2. `AuthController` 接收请求
3. `AuthServiceImpl` 按邮箱查询 `sys_user`
4. 校验用户是否存在
5. 校验 `deleted = 0`
6. 校验用户是否启用：`status = 1`
7. 使用 `BCryptPasswordEncoder.matches()` 比对密码
8. 登录成功后更新：
   - `last_login_time`
   - `last_login_ip`
9. 返回一个模拟 `token` 和用户基础信息

### 3.7 数据库存储说明

登录本身不会新增记录，只会更新 `sys_user` 表中的登录信息。

涉及表：`sys_user`

关键字段：

| 字段 | 说明 |
|---|---|
| id | 用户主键 |
| username | 登录账号 |
| password | BCrypt 加密后的密码 |
| role | 角色 |
| real_name | 真实姓名 |
| email | 登录邮箱 |
| status | 状态：0禁用，1启用 |
| deleted | 逻辑删除：0未删，1已删 |
| last_login_time | 最后登录时间 |
| last_login_ip | 最后登录 IP |

登录成功后的 SQL 语义：

```sql
UPDATE sys_user
SET last_login_time = NOW(),
    last_login_ip = '客户端IP'
WHERE id = ?;
```

---

## 4. 申请接口

### 4.1 接口信息

- 路径：`POST /api/auth/apply`
- 说明：提交管理员申请
- Content-Type：`application/json`

### 4.2 请求参数

| 字段 | 类型 | 必填 | 说明 |
|---|---|---:|---|
| contactName | string | 是 | 联系人姓名，对应页面“您的姓名” |
| companyName | string | 否 | 企业名称 |
| email | string | 是 | 联系邮箱 |
| username | string | 否 | 申请账号，不传时自动生成 |
| password | string | 否 | 初始密码，不传时自动生成 |
| purpose | string | 是 | 需求说明 |
| verifyCode | string | 否 | 验证码预留字段 |

### 4.3 请求示例

```json
{
  "contactName": "张三",
  "companyName": "成都某运输公司",
  "email": "zhangsan@example.com",
  "purpose": "希望接入驾驶员监测与预警功能",
  "username": "zhangsan.admin",
  "password": "12345678",
  "verifyCode": "1234"
}
```

### 4.4 成功返回示例

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "applyId": 12,
    "status": "PENDING",
    "message": "申请已提交，我们将在24小时内与您联系",
    "suggestedUsername": "zhangsan.admin"
  }
}
```

### 4.5 失败返回示例

```json
{
  "code": 400,
  "message": "该邮箱已存在账号或待审核申请，请勿重复提交",
  "data": null
}
```

### 4.6 申请流程

1. 前端从申请表单提交数据
2. `AuthController` 接收请求
3. `AuthServiceImpl` 先校验邮箱和用户名是否重复
4. 如果未传 `username`，系统自动按邮箱前缀生成，例如：
   - `zhangsan@example.com` -> `zhangsan.admin`
5. 如果未传 `password`，系统自动生成初始密码
6. 使用 `BCryptPasswordEncoder` 对密码加密
7. 组装 `purpose` 存储摘要，格式为：
   - `联系人：xxx；企业：xxx；需求：xxx`
8. 写入 `admin_register_apply`
9. 插入成功后，调用邮件通知服务
10. 系统向通知邮箱 `1530893347@qq.com` 发送一封新的申请通知邮件
11. 返回申请成功结果

### 4.7 数据库存储说明

涉及表：`admin_register_apply`

关键字段：

| 字段 | 说明 |
|---|---|
| id | 申请记录主键 |
| email | 申请邮箱 |
| username | 申请账号 |
| password | BCrypt 加密后的密码 |
| purpose | 存储联系人、企业、需求摘要 |
| verify_code | 验证码 |
| apply_status | 申请状态：0待审核，1通过，2拒绝 |
| review_by | 审核人 |
| review_time | 审核时间 |
| review_reason | 审核原因 |
| deleted | 逻辑删除 |
| create_time | 创建时间 |
| update_time | 更新时间 |

实际存储示例：

```sql
INSERT INTO admin_register_apply (
  email,
  username,
  password,
  purpose,
  verify_code,
  apply_status,
  deleted
) VALUES (
  'zhangsan@example.com',
  'zhangsan.admin',
  '$2a$10$xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx',
  '联系人：张三；企业：成都某运输公司；需求：希望接入驾驶员监测与预警功能',
  '1234',
  0,
  0
);
```

---

## 5. 申请邮件通知

### 5.1 功能说明

申请成功后，系统自动发送通知邮件到：

- `1530893347@qq.com`

### 5.2 触发时机

- `admin_register_apply` 插入成功后立即发送

### 5.3 邮件内容包含

- 申请ID
- 联系人
- 企业名称
- 申请邮箱
- 申请账号
- 验证码
- 需求说明
- 数据库存储摘要

### 5.4 配置位置

`backend/src/main/resources/application.yml`

```yaml
spring:
  mail:
    host: smtp.qq.com
    port: 587
    username: ""
    password: ""
    default-encoding: UTF-8
    properties:
      mail:
        smtp:
          auth: true
          starttls:
            enable: true
            required: true

app:
  mail:
    notify-to: 1530893347@qq.com
```

### 5.5 注意事项

要真正发邮件，必须配置一个真实的发件邮箱和 SMTP 授权码：

- `spring.mail.username`：你的发件 QQ 邮箱
- `spring.mail.password`：该邮箱的 SMTP 授权码，不是 QQ 登录密码

如果这两个值为空，邮件功能无法真正发送成功。

---

## 6. 代码文件清单

### 控制器

- `backend/src/main/java/com/jianwei/supervision/controller/AuthController.java`
- `backend/src/main/java/com/jianwei/supervision/controller/ApiOutlineController.java`

### 业务层

- `backend/src/main/java/com/jianwei/supervision/service/AuthService.java`
- `backend/src/main/java/com/jianwei/supervision/service/impl/AuthServiceImpl.java`
- `backend/src/main/java/com/jianwei/supervision/service/MailNotifyService.java`
- `backend/src/main/java/com/jianwei/supervision/service/impl/MailNotifyServiceImpl.java`

### 数据对象

- `backend/src/main/java/com/jianwei/supervision/dto/auth/LoginRequest.java`
- `backend/src/main/java/com/jianwei/supervision/dto/auth/AdminApplyRequest.java`
- `backend/src/main/java/com/jianwei/supervision/vo/auth/LoginResponse.java`
- `backend/src/main/java/com/jianwei/supervision/vo/auth/AdminApplyResponse.java`

### 实体与 Mapper

- `backend/src/main/java/com/jianwei/supervision/entity/SysUser.java`
- `backend/src/main/java/com/jianwei/supervision/entity/AdminRegisterApply.java`
- `backend/src/main/java/com/jianwei/supervision/mapper/SysUserMapper.java`
- `backend/src/main/java/com/jianwei/supervision/mapper/AdminRegisterApplyMapper.java`

### 配置与通用类

- `backend/src/main/java/com/jianwei/supervision/config/PasswordConfig.java`
- `backend/src/main/java/com/jianwei/supervision/config/MailNotifyProperties.java`
- `backend/src/main/java/com/jianwei/supervision/common/ApiResponse.java`
- `backend/src/main/java/com/jianwei/supervision/common/GlobalExceptionHandler.java`
- `backend/src/main/resources/application.yml`

---

## 7. 当前测试状态

### 已完成

- Java 环境已确认可用
- 认证/申请后端结构已补齐
- 申请邮件通知逻辑已补齐
- Markdown 文档已生成

### 仍需你提供/确认

要完成“真实发邮件测试”，你还需要提供或配置：

1. 一个可用的 QQ 发件邮箱
2. 对应 SMTP 授权码
3. 填入：

```yaml
spring:
  mail:
    username: 你的QQ邮箱
    password: 你的SMTP授权码
```

没有这个配置，我不能替你把邮件真实发送到 `1530893347@qq.com`。

---

## 8. 推荐联调顺序

1. 配好数据库连接
2. 配好 `spring.mail.username` 和 `spring.mail.password`
3. 启动后端
4. 用 Postman 或前端页面调用：
   - `POST /api/auth/login`
   - `POST /api/auth/apply`
5. 查看数据库：
   - `sys_user`
   - `admin_register_apply`
6. 查看邮箱是否收到申请通知
