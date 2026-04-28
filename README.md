# 见微 | 驾驶监管

当前项目采用单仓库结构：
- 前端（Vue）：仓库根目录
- 后端（Spring Boot + MyBatis-Plus）：`backend/`
- 数据库脚本：`database_init.sql`
- Redis 设计：`docs/redis-design.md`

## 前端启动
1. 安装依赖：`npm install`
2. 启动开发：`npm run dev`

## 后端启动
1. 先执行数据库初始化脚本：`database_init.sql`
2. 修改 `backend/src/main/resources/application.yml` 中的 MySQL/Redis 账号密码
3. 进入后端目录并启动：
   - `cd backend`
   - `mvn spring-boot:run`

## 后端基础接口
- `GET /api/health/ping`：服务健康检查
- `GET /api/health/redis`：Redis 连通性检查

## 说明
- 当前阶段短信/电话预警接口暂不接入，后续预留扩展。
- 超级管理员初始化账号按需求为：`wcxt / 111`（建议后续强制改密）。
