# Redis 设计（见微 | 驾驶监管）

## 1. 设计目标
- 支撑登录态、在线状态、实时预警流、首页聚合统计的高频读写
- 只做缓存和实时态，不替代 MySQL 的业务主存储

## 2. Key 命名规范
- 统一前缀：`jw:`
- 推荐格式：`jw:{模块}:{子模块}:{业务主键}`
- 示例：`jw:auth:token:1001:xxx`

## 3. 核心 Key 规划

### 3.1 鉴权与会话
- `jw:auth:token:{userId}:{token}` -> `1`，TTL = 7d
  - 用途：服务端校验 token 是否仍有效
- `jw:auth:user_tokens:{userId}` -> Set(token1, token2...)，TTL = 7d
  - 用途：单用户多端登录管理、批量下线
- `jw:auth:blacklist:{token}` -> `1`，TTL = token 剩余有效期
  - 用途：退出登录后立即失效

### 3.2 在线驾驶员与心跳
- `jw:online:driver:{driverId}` -> 最近心跳时间戳，TTL = 90s
  - 用途：判断驾驶员是否在线
- `jw:online:drivers` -> ZSet(score=最后心跳时间戳, member=driverId)
  - 用途：快速统计在线驾驶员数、查看最近在线顺序

### 3.3 实时预警流
- `jw:alert:stream:global` -> List(JSON)，保留最近 200 条，TTL = 24h
  - 用途：管理员首页实时预警滚动流
- `jw:alert:stream:driver:{driverId}` -> List(JSON)，保留最近 100 条，TTL = 24h
  - 用途：驾驶员个人实时预警流
- `jw:alert:dedup:{driverId}:{behaviorType}` -> 最近一次告警时间，TTL = 10s
  - 用途：短时间去重，避免同类告警风暴

### 3.4 首页统计缓存（管理员）
- `jw:dashboard:kpi:today` -> Hash，TTL = 30s
  - 字段：`alertCount` `onlineDriverCount` `avgScore` `pendingAppealCount`
- `jw:dashboard:trend:score:30d` -> JSON，TTL = 5min
  - 用途：30天评分趋势图缓存

### 3.5 限流与防刷（可选）
- `jw:rate:login:ip:{ip}` -> 计数器，TTL = 1min
- `jw:rate:login:user:{username}` -> 计数器，TTL = 5min

## 4. 写入策略
- MySQL 为准：先写 MySQL，再更新/删除 Redis
- 实时事件：先写 Redis 流用于展示，再异步落库（后续可做）

## 5. 过期策略建议
- 实时流和在线态必须设置 TTL，防止长期堆积
- 趋势统计缓存设置较短 TTL（30s~5min）平衡实时性与性能

## 6. 当前阶段实现优先级
1. 鉴权 token + 黑名单
2. 在线心跳
3. 实时预警流
4. 首页 KPI 缓存
