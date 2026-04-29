# 后端测试执行文档

## 1. 测试前置条件

1. 已执行 `docs/database_init.sql`
2. MySQL 已启动
3. Redis 已启动
4. `backend/src/main/resources/application.yml` 中数据库配置可正常连接
5. Maven 依赖源可访问

---

## 2. 启动命令

```bash
mvn -f backend/pom.xml clean compile
mvn -f backend/pom.xml spring-boot:run
```

启动成功后访问：

- `http://localhost:8080/doc.html`
- `http://localhost:8080/swagger-ui.html`

---

## 3. 默认测试账号

管理员登录：

```text
email: admin@example.com
password: 111
```

---

## 4. 接口测试用例

## 4.1 登录

### 请求

`POST /api/auth/login`

```json
{
  "email": "admin@example.com",
  "password": "111"
}
```

### 预期

- 返回 `code = 200`
- `data.token` 不为空
- `data.userInfo.role = 1`

---

## 4.2 当前用户

### 请求

`GET /api/auth/me?userId=1`

### 预期

- 返回管理员信息

---

## 4.3 消息列表

### 请求

`GET /api/notifications?userId=1&page=1&pageSize=20`

### 预期

- 返回 5 条以上模拟消息
- 包含 `notice/alert/policy/assessment/internal` 类型

---

## 4.4 单条消息已读

### 请求

`POST /api/notifications/1/read?userId=1`

### 预期

- 返回成功
- 再查未读数应减少或保持不重复增加

---

## 4.5 驾驶员列表

### 请求

`GET /api/admin/drivers?page=1&pageSize=10`

### 预期

- 返回至少 3 条驾驶员模拟数据
- 含姓名、工号、车牌、在线状态、评分

---

## 4.6 驾驶员详情

### 请求

`GET /api/admin/drivers/1`

### 预期

- 返回基础档案
- 返回 `docs`
- 返回 `monthlyReports`
- 返回 `violations`

---

## 4.7 新增驾驶员

### 请求

`POST /api/admin/drivers`

```json
{
  "createdBy": 1,
  "name": "接口测试驾驶员",
  "employeeId": "EMPTEST01",
  "idCardNo": "440100199401011111",
  "licenseNo": "LICTEST01",
  "licenseType": "A2",
  "gender": 1,
  "birthDate": "1994-01-01",
  "address": "测试地址",
  "emergencyContact": "测试联系人",
  "emergencyPhone": "13911112222",
  "hireDate": "2024-01-01",
  "status": 1,
  "lastMedicalCheck": "2025-01-01",
  "email": "driver.test01@example.com",
  "phone": "13811112222",
  "avatarUrl": "https://example.com/avatar.png",
  "password": "123456"
}
```

### 预期

- 返回新 `id`
- 查询列表能看到该驾驶员
- 自动生成 6 个默认材料项
- 自动生成安全画像初始记录

---

## 4.8 新增消息

### 请求

`POST /api/admin/notifications`

```json
{
  "title": "接口测试通知",
  "content": "用于接口联调测试",
  "type": "notice",
  "authorName": "测试管理员",
  "publisherId": 1,
  "targetRole": 3,
  "pinned": false,
  "status": 1
}
```

### 预期

- 返回新 `id`
- 列表中能查询到该消息

---

## 4.9 新增月报

### 请求

`POST /api/admin/monthly-reports`

```json
{
  "driverId": 1,
  "reportMonth": "2026.05",
  "reportTitle": "2026.05 联调月报",
  "reportSummary": "接口测试月报",
  "avgSessionScore": "91.5",
  "totalViolations": 2,
  "reportJson": "{}",
  "generateStatus": 1,
  "pushStatus": 0
}
```

### 预期

- 返回新 `id`
- 月报列表中能查到该数据

---

## 4.10 管理员申请

### 请求

`POST /api/auth/apply`

```json
{
  "contactName": "测试申请人",
  "companyName": "测试企业",
  "email": "apply.test@example.com",
  "purpose": "希望接入驾驶监管平台"
}
```

### 预期

- 返回 `PENDING`
- 申请列表能查询到该记录

---

## 5. 当前已知问题

当前开发环境存在 Maven 仓库 DNS 解析失败，因此我这边无法在当前机器上完成最终的：

- `mvn compile`
- `spring-boot:run`
- 实际 HTTP 回归测试

如果你的机器能正常访问 Maven 依赖源，按照本文档即可继续完成真实启动验证。
