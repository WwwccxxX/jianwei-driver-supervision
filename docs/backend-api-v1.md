# 后端接口与联调测试文档（当前实现版）

本文档对应当前仓库 `backend/` 中已经补齐的基础后端能力，目标是：

- 不修改前端 UI
- 先完成登录与基础 CRUD
- 支持 Knife4j
- 自动初始化模拟数据
- 方便你重建数据库后直接联调

---

## 1. 当前已完成功能

### 1.1 认证与申请

已实现：

- `POST /api/auth/login` 登录
- `GET /api/auth/me` 获取当前用户
- `POST /api/auth/logout` 退出登录
- `POST /api/auth/apply` 提交管理员申请
- `GET /api/auth/applies` 申请列表
- `POST /api/auth/applies/{id}/review` 审核申请

### 1.2 消息中心 / 铃铛通知

已实现：

- `GET /api/notifications` 消息列表
- `GET /api/notifications/{id}` 消息详情
- `POST /api/notifications/{id}/read` 单条已读
- `POST /api/notifications/read-all` 全部已读
- `GET /api/notifications/unread-count` 未读数
- `POST /api/admin/notifications` 新增消息
- `PUT /api/admin/notifications/{id}` 修改消息
- `DELETE /api/admin/notifications/{id}` 删除消息

### 1.3 驾驶员档案

已实现：

- `GET /api/admin/drivers` 驾驶员分页列表
- `GET /api/admin/drivers/{id}` 驾驶员详情
- `POST /api/admin/drivers` 新增驾驶员
- `PUT /api/admin/drivers/{id}` 修改驾驶员
- `DELETE /api/admin/drivers/{id}` 删除驾驶员
- `GET /api/admin/drivers/{id}/documents` 驾驶员证件列表
- `GET /api/admin/drivers/{id}/safety-profile` 安全画像摘要
- `GET /api/admin/drivers/{id}/monthly-reports` 驾驶员月报月份列表

### 1.4 驾驶员证件材料

已实现：

- `GET /api/admin/driver-documents?driverId=1`
- `POST /api/admin/driver-documents`
- `PUT /api/admin/driver-documents/{id}`
- `DELETE /api/admin/driver-documents/{id}`

### 1.5 月报管理

已实现：

- `GET /api/admin/monthly-reports`
- `GET /api/admin/monthly-reports/{id}`
- `POST /api/admin/monthly-reports`
- `PUT /api/admin/monthly-reports/{id}`
- `DELETE /api/admin/monthly-reports/{id}`

---

## 2. 统一响应格式

成功：

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

失败：

```json
{
  "code": 400,
  "message": "参数错误",
  "data": null
}
```

分页：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "list": [],
    "total": 0,
    "page": 1,
    "pageSize": 10
  }
}
```

---

## 3. Knife4j / OpenAPI

后端已接入：

- `springdoc-openapi`
- `knife4j-openapi3`

启动成功后可访问：

- Knife4j：`http://localhost:8080/doc.html`
- Swagger UI：`http://localhost:8080/swagger-ui.html`
- OpenAPI JSON：`http://localhost:8080/v3/api-docs`

---

## 4. 默认模拟数据

项目启动时会自动补充基础模拟数据。

### 4.1 默认管理员

> 注意：当前登录使用的是邮箱，不是用户名。

默认账号：

- 邮箱：`admin@example.com`
- 密码：`111`
- 用户名：`wcxt`
- 角色：超级管理员

### 4.2 默认驾驶员

会自动生成 3 个驾驶员，包含：

- 基础档案
- 车辆绑定
- 在线/离线流状态
- 违规记录
- 证件材料
- 安全画像
- 月报

### 4.3 默认消息通知

会自动生成 5 条消息，类型覆盖：

- `notice`
- `alert`
- `assessment`
- `policy`
- `internal`

---

## 5. 关键接口示例

## 5.1 登录

`POST /api/auth/login`

```json
{
  "email": "admin@example.com",
  "password": "111"
}
```

成功返回示例：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "token": "Bearer xxx",
    "userInfo": {
      "id": 1,
      "username": "wcxt",
      "realName": "超级管理员",
      "email": "admin@example.com",
      "phone": "13800000000",
      "role": 1,
      "avatarUrl": null
    }
  }
}
```

## 5.2 获取消息列表

`GET /api/notifications?userId=1&page=1&pageSize=20`

## 5.3 新增消息

`POST /api/admin/notifications`

```json
{
  "title": "测试公告",
  "content": "这是用于联调的测试公告",
  "type": "notice",
  "authorName": "系统管理员",
  "publisherId": 1,
  "targetRole": 3,
  "pinned": true,
  "status": 1
}
```

## 5.4 获取驾驶员列表

`GET /api/admin/drivers?page=1&pageSize=10`

## 5.5 新增驾驶员

`POST /api/admin/drivers`

```json
{
  "createdBy": 1,
  "name": "测试驾驶员",
  "employeeId": "EMP99001",
  "idCardNo": "440100199301011234",
  "licenseNo": "LIC99001",
  "licenseType": "A1",
  "gender": 1,
  "birthDate": "1993-01-01",
  "address": "广州市天河区",
  "emergencyContact": "家属",
  "emergencyPhone": "13912345678",
  "hireDate": "2023-06-01",
  "status": 1,
  "lastMedicalCheck": "2025-03-01",
  "email": "driver99001@example.com",
  "phone": "13812345678",
  "avatarUrl": "https://example.com/avatar.png",
  "password": "123456"
}
```

## 5.6 新增月报

`POST /api/admin/monthly-reports`

```json
{
  "driverId": 1,
  "reportMonth": "2026.05",
  "reportTitle": "2026.05 月报",
  "reportSummary": "本月总体表现稳定",
  "avgSessionScore": "95.5",
  "totalViolations": 1,
  "reportJson": "{}",
  "generateStatus": 1,
  "pushStatus": 1
}
```

---

## 6. 推荐联调顺序

建议你按下面顺序联调：

1. 执行 `docs/database_init.sql`
2. 启动 MySQL、Redis
3. 启动后端
4. 打开 Knife4j 检查接口是否可见
5. 先测登录 `POST /api/auth/login`
6. 再测消息列表 `GET /api/notifications`
7. 再测驾驶员列表 `GET /api/admin/drivers`
8. 再测驾驶员详情、证件、月报
9. 最后测新增、修改、删除

---

## 7. 本次后端实现说明

本次实现遵循：

- 不改前端 UI
- 后端字段尽量贴近现有前端页面结构
- 优先完成基础 CRUD
- 视频相关接口暂时不做强实现，只保留数据库表支持

其中：

### 已对齐前端的数据块

- 登录页
- 申请页
- Header 铃铛
- AnnouncementDrawer 消息抽屉
- DriverProfiles 驾驶员档案页

### 暂未完成的高级能力

- 真正的 JWT 鉴权与拦截器
- 真实文件上传
- 视频流播放 / 回放接口
- 安全画像复杂计算
- 月报 PDF 真生成
- 操作日志自动 AOP 记录

这些不影响当前前端基础联调和 CRUD。

---

## 8. 测试结论与当前阻塞

### 8.1 已完成

我已经完成：

- 后端控制器、Service、实体、Mapper 扩展
- Knife4j 接入配置
- MyBatis-Plus 分页配置
- 模拟数据自动初始化
- 基础静态校验

### 8.2 已通过的检查

已通过本地代码诊断，无明显 Java 语法 / IDE lint 错误。

### 8.3 当前未完成的“真实启动验证”原因

当前机器存在 **Maven 仓库 DNS 解析失败** 问题，表现为：

- 无法解析 `maven.aliyun.com`
- 无法解析 `repo.maven.apache.org`

因此现在阻塞在：

- 依赖下载
- `mvn compile`
- `mvn spring-boot:run`
- 接口真实启动后联调

也就是说：

**现在不是代码先报编译错误，而是当前环境无法联网解析 Maven 依赖源。**

---

## 9. 你本地启动成功后的验收清单

当你的 Maven 网络恢复后，请按下面清单验收：

### 9.1 编译

```bash
mvn -f backend/pom.xml clean compile
```

### 9.2 启动

```bash
mvn -f backend/pom.xml spring-boot:run
```

### 9.3 打开接口文档

访问：

```text
http://localhost:8080/doc.html
```

### 9.4 验证接口

至少验证：

- 登录成功
- `me` 成功
- 消息列表成功
- 驾驶员列表成功
- 驾驶员详情成功
- 新增驾驶员成功
- 新增消息成功
- 新增月报成功

---

## 10. 后续建议

下一步建议继续做：

1. 真正的 token 鉴权
2. 文件上传接口
3. 违规记录 CRUD
4. 安全画像详情接口
5. 视频相关接口
6. 操作日志自动记录

如果你要我继续，我下一步会直接补：

- `JWT + 登录态拦截`
- `违规记录 CRUD`
- `操作日志` 
- `文件上传占位接口`
