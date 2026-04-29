# 后端正式接口文档（v1）

本文档用于支撑当前前端页面在 **不修改 UI** 的前提下接入真实后端接口。

适用范围：
- 前端：仓库根目录 `src/`
- 后端：`backend/`
- 数据库升级：`docs/database-upgrade-v2.sql`

---

## 1. 设计原则

1. 后端字段尽量贴合现有前端展示字段
2. 前端仅做接口接入、少量字段映射，不重构 UI
3. 空态逻辑由后端真实数据驱动
4. 统一鉴权、统一响应体、统一分页格式

---

## 2. 统一约定

### 2.1 Base URL

```text
/api
```

### 2.2 统一响应格式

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

### 2.3 分页返回格式

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "list": [],
    "page": 1,
    "pageSize": 10,
    "total": 100
  }
}
```

### 2.4 鉴权

除登录、申请、健康检查外，其余接口统一要求：

```http
Authorization: Bearer <token>
```

### 2.5 时间格式

- 日期：`yyyy-MM-dd`
- 日期时间：`yyyy-MM-dd HH:mm:ss`
- 月报月份：`yyyy.MM`

---

## 3. 认证与用户模块

### 3.1 用户登录
- 方法：`POST`
- 路径：`/api/auth/login`
- 说明：管理员、超级管理员、驾驶员登录

请求：

```json
{
  "email": "admin@example.com",
  "password": "123456"
}
```

返回：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "token": "Bearer xxx",
    "userInfo": {
      "id": 1,
      "username": "admin01",
      "realName": "系统管理员",
      "email": "admin@example.com",
      "phone": "13800000000",
      "role": 2,
      "avatarUrl": "https://example.com/avatar.png"
    }
  }
}
```

### 3.2 获取当前登录用户
- 方法：`GET`
- 路径：`/api/auth/me`

### 3.3 退出登录
- 方法：`POST`
- 路径：`/api/auth/logout`

### 3.4 提交管理员申请
- 方法：`POST`
- 路径：`/api/auth/apply`

### 3.5 管理员申请列表
- 方法：`GET`
- 路径：`/api/admin/applications`

### 3.6 审核管理员申请
- 方法：`POST`
- 路径：`/api/admin/applications/{id}/review`

请求：

```json
{
  "status": "APPROVED",
  "reason": "审核通过"
}
```

---

## 4. 消息中心 / 铃铛通知模块

### 4.1 获取消息列表
- 方法：`GET`
- 路径：`/api/notifications`
- 对应前端：
  - `src/components/admin/Header.vue`
  - `src/components/admin/AnnouncementDrawer.vue`

查询参数：

| 参数 | 类型 | 必填 | 说明 |
|---|---|---:|---|
| keyword | string | 否 | 搜索标题/内容 |
| type | string | 否 | `notice/alert/policy/assessment/internal` |
| onlyUnread | boolean | 否 | 是否仅看未读 |
| page | number | 否 | 页码 |
| pageSize | number | 否 | 每页条数 |

返回：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "list": [
      {
        "id": 101,
        "title": "今日驾驶前核验已完成，请确认班次信息",
        "content": "系统已为您完成今日驾驶资质校验...",
        "type": "notice",
        "author": "调度中心",
        "date": "2026-04-29 07:40:00",
        "isPinned": true,
        "isRead": false,
        "readCount": 86
      }
    ],
    "unreadCount": 3,
    "page": 1,
    "pageSize": 20,
    "total": 6
  }
}
```

### 4.2 获取消息详情
- 方法：`GET`
- 路径：`/api/notifications/{id}`

### 4.3 标记单条已读
- 方法：`POST`
- 路径：`/api/notifications/{id}/read`

### 4.4 全部标为已读
- 方法：`POST`
- 路径：`/api/notifications/read-all`

### 4.5 获取未读数量
- 方法：`GET`
- 路径：`/api/notifications/unread-count`
- 说明：用于控制铃铛红点显示/隐藏

返回：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "unreadCount": 3
  }
}
```

### 4.6 管理员发布消息
- 方法：`POST`
- 路径：`/api/admin/notifications`

### 4.7 更新消息
- 方法：`PUT`
- 路径：`/api/admin/notifications/{id}`

### 4.8 删除消息
- 方法：`DELETE`
- 路径：`/api/admin/notifications/{id}`

### 4.9 置顶/取消置顶
- 方法：`PATCH`
- 路径：`/api/admin/notifications/{id}/pin`

---

## 5. 驾驶员档案模块（管理员端）

对应前端页面：`src/views/admin/DriverProfiles.vue`

### 5.1 获取驾驶员列表
- 方法：`GET`
- 路径：`/api/admin/drivers`

查询参数：

| 参数 | 类型 | 必填 | 说明 |
|---|---|---:|---|
| keyword | string | 否 | 搜姓名、工号、车牌、手机号 |
| licenseType | string | 否 | A1/A2/B1/B2/C1 |
| status | string | 否 | active/suspended/on-leave |
| page | number | 否 | 页码 |
| pageSize | number | 否 | 每页条数 |

返回：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "list": [
      {
        "id": 1,
        "name": "张建军",
        "employeeId": "EMP88021",
        "avatar": "https://example.com/avatar.png",
        "phone": "138-0012-8890",
        "email": "zhang.jj@fleet.com",
        "entryDate": "2020-05-12",
        "status": "active",
        "isOnline": true,
        "vehiclePlate": "粤A·88888",
        "score": 96,
        "safetyRating": 4.8,
        "tags": ["金牌驾驶员", "十年无事故"],
        "licenseType": "A1",
        "lastMedicalCheck": "2026-01-15",
        "lastLogin": "2026-04-26 09:30:00",
        "totalTrips": 1250,
        "totalViolations": 2,
        "gender": "男",
        "age": 42,
        "address": "广东省广州市天河区...",
        "safetyProfileStatus": "ready"
      }
    ],
    "page": 1,
    "pageSize": 10,
    "total": 100
  }
}
```

### 5.2 获取驾驶员详情
- 方法：`GET`
- 路径：`/api/admin/drivers/{id}`

返回：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "id": 1,
    "name": "张建军",
    "employeeId": "EMP88021",
    "avatar": "https://example.com/avatar.png",
    "phone": "138-0012-8890",
    "email": "zhang.jj@fleet.com",
    "entryDate": "2020-05-12",
    "status": "active",
    "isOnline": true,
    "vehiclePlate": "粤A·88888",
    "score": 96,
    "safetyRating": 4.8,
    "tags": ["金牌驾驶员", "十年无事故"],
    "password": "******",
    "licenseType": "A1",
    "lastMedicalCheck": "2026-01-15",
    "lastLogin": "2026-04-26 09:30:00",
    "totalTrips": 1250,
    "totalViolations": 2,
    "gender": "男",
    "age": 42,
    "address": "广东省广州市天河区...",
    "safetyProfileStatus": "ready",
    "violations": [],
    "docs": [],
    "monthlyReports": []
  }
}
```

### 5.3 新建驾驶员
- 方法：`POST`
- 路径：`/api/admin/drivers`

### 5.4 更新驾驶员
- 方法：`PUT`
- 路径：`/api/admin/drivers/{id}`

### 5.5 删除驾驶员
- 方法：`DELETE`
- 路径：`/api/admin/drivers/{id}`

### 5.6 更新驾驶员状态
- 方法：`PATCH`
- 路径：`/api/admin/drivers/{id}/status`

请求：

```json
{
  "status": "suspended"
}
```

### 5.7 上传驾驶员头像
- 方法：`POST`
- 路径：`/api/admin/drivers/{id}/avatar`
- Content-Type：`multipart/form-data`

### 5.8 获取驾驶员违规历史
- 方法：`GET`
- 路径：`/api/admin/drivers/{id}/violations`

返回：

```json
{
  "code": 200,
  "message": "success",
  "data": [
    {
      "id": "VIO_88021",
      "time": "2026-04-26 14:30:00",
      "type": "分心驾驶告警",
      "riskLevel": "中风险"
    }
  ]
}
```

说明：如果返回空数组，前端显示“暂无违规历史记录”。

### 5.9 获取驾驶员安全画像
- 方法：`GET`
- 路径：`/api/admin/drivers/{id}/safety-profile`

返回：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "status": "processing",
    "scoreTrend": [],
    "riskTags": [],
    "summary": ""
  }
}
```

说明：当 `status = processing` 时，前端显示“安全画像生成中”。

### 5.10 获取驾驶员电子档案
- 方法：`GET`
- 路径：`/api/admin/drivers/{id}/documents`

返回：

```json
{
  "code": 200,
  "message": "success",
  "data": [
    {
      "name": "身份证正面",
      "uploaded": true,
      "fileUrl": "https://example.com/id-front.jpg"
    },
    {
      "name": "驾驶员副页",
      "uploaded": false,
      "fileUrl": null
    }
  ]
}
```

### 5.11 上传驾驶员电子档案
- 方法：`POST`
- 路径：`/api/admin/drivers/{id}/documents`
- Content-Type：`multipart/form-data`

表单字段：
- `docType`
- `file`

### 5.12 获取驾驶员月度报告列表
- 方法：`GET`
- 路径：`/api/admin/drivers/{id}/monthly-reports`

返回：

```json
{
  "code": 200,
  "message": "success",
  "data": ["2026.04", "2026.03", "2026.02"]
}
```

### 5.13 获取单月报告详情
- 方法：`GET`
- 路径：`/api/admin/drivers/{id}/monthly-reports/{month}`

---

## 6. 违规管理模块

### 6.1 获取违规记录列表
- 方法：`GET`
- 路径：`/api/admin/violations`

查询参数：
- `keyword`
- `driverId`
- `riskLevel`
- `reviewStatus`
- `page`
- `pageSize`

### 6.2 获取违规详情
- 方法：`GET`
- 路径：`/api/admin/violations/{id}`

### 6.3 审核违规记录
- 方法：`POST`
- 路径：`/api/admin/violations/{id}/review`

请求：

```json
{
  "reviewStatus": "CONFIRMED",
  "reviewNote": "确认违规，保留扣分"
}
```

### 6.4 导出违规记录
- 方法：`GET`
- 路径：`/api/admin/violations/export`

---

## 7. 驾驶员端违规与申诉模块

### 7.1 获取我的违规记录
- 方法：`GET`
- 路径：`/api/driver/me/violations`

### 7.2 获取我的违规详情
- 方法：`GET`
- 路径：`/api/driver/me/violations/{id}`

### 7.3 提交申诉
- 方法：`POST`
- 路径：`/api/driver/me/violations/{id}/appeals`

请求：

```json
{
  "reason": "请详细描述申诉原因",
  "attachments": [
    "https://example.com/file1.mp4"
  ]
}
```

### 7.4 获取我的申诉列表
- 方法：`GET`
- 路径：`/api/driver/me/appeals`

### 7.5 获取申诉详情
- 方法：`GET`
- 路径：`/api/driver/me/appeals/{id}`

---

## 8. 监控与回放模块

### 8.1 获取监控总览
- 方法：`GET`
- 路径：`/api/admin/monitor/overview`

### 8.2 获取实时流列表
- 方法：`GET`
- 路径：`/api/admin/monitor/streams`

### 8.3 获取单个流详情
- 方法：`GET`
- 路径：`/api/admin/monitor/streams/{id}`

### 8.4 获取回放行程列表
- 方法：`GET`
- 路径：`/api/admin/playback/sessions`

### 8.5 获取回放详情
- 方法：`GET`
- 路径：`/api/admin/playback/sessions/{id}`

### 8.6 获取回放媒体地址
- 方法：`GET`
- 路径：`/api/admin/playback/sessions/{id}/media`

---

## 9. 仪表盘与统计模块

### 9.1 获取管理员首页概览
- 方法：`GET`
- 路径：`/api/admin/dashboard/overview`

### 9.2 获取驾驶员增长趋势
- 方法：`GET`
- 路径：`/api/admin/dashboard/driver-growth`

### 9.3 获取准驾类型分布
- 方法：`GET`
- 路径：`/api/admin/dashboard/license-distribution`

### 9.4 获取安全评分统计
- 方法：`GET`
- 路径：`/api/admin/dashboard/safety-stats`

### 9.5 获取待审核概览
- 方法：`GET`
- 路径：`/api/admin/dashboard/pending-summary`

---

## 10. 超级管理员模块

### 10.1 获取管理员列表
- 方法：`GET`
- 路径：`/api/super-admin/admins`

### 10.2 新建管理员
- 方法：`POST`
- 路径：`/api/super-admin/admins`

### 10.3 更新管理员
- 方法：`PUT`
- 路径：`/api/super-admin/admins/{id}`

### 10.4 更新管理员状态
- 方法：`PATCH`
- 路径：`/api/super-admin/admins/{id}/status`

---

## 11. 文件上传模块

### 11.1 通用文件上传
- 方法：`POST`
- 路径：`/api/files/upload`
- Content-Type：`multipart/form-data`

返回：

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "fileName": "id-card-front.jpg",
    "fileUrl": "https://example.com/upload/id-card-front.jpg",
    "fileSize": 123456,
    "mimeType": "image/jpeg"
  }
}
```

---

## 12. 健康检查

### 12.1 服务健康检查
- 方法：`GET`
- 路径：`/api/health/ping`

### 12.2 Redis 健康检查
- 方法：`GET`
- 路径：`/api/health/redis`

---

## 13. 数据库改动结论

为保证前端后续只接接口、不改 UI，数据库需要执行：

- `docs/database-upgrade-v2.sql`

核心新增能力包括：
- 系统通知表
- 消息已读状态表
- 驾驶员电子档案表
- 驾驶员月度报告表
- 驾驶员安全画像表
- 文件上传记录表
- 驾驶员聚合快照表
- `driver_profile` 补工号、准驾类型、评分等字段
- `violation_record` 补审核字段

---

## 14. 推荐后端开发顺序

第一阶段：
1. Auth/JWT
2. Notification 模块
3. Driver 模块
4. Driver Documents 模块
5. Driver Safety Profile 模块
6. Driver Monthly Reports 模块
7. Violation 模块

第二阶段：
1. Dashboard 聚合接口
2. Monitor / Playback
3. Super Admin 管理
4. 文件上传统一接入 MinIO/本地存储

---

## 15. 注意事项

1. 当前 `backend/src/main/resources/application.yml` 中包含邮件账号和授权码，建议改为环境变量。
2. 若 MySQL 版本低于 8，`JSON` 字段仍可用，但 `ADD COLUMN IF NOT EXISTS` 兼容性需确认。
3. 若你的 MySQL 版本不支持某些 `IF NOT EXISTS` 语法，可拆成显式迁移脚本执行。
