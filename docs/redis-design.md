# Redis 使用说明（见微 | 驾驶监管）

本文档回答 4 个问题：

1. 这个项目现在有没有用 Redis
2. 现在已经接到什么程度
3. 后续哪些地方必须或适合用 Redis
4. 你本地怎么连、怎么验证、怎么在代码里用

---

## 1. 当前结论

### 1.1 项目现在“有接 Redis 吗”
有。

你当前后端已经具备 Redis 基础接入能力，包括：

- Maven 依赖已引入：`spring-boot-starter-data-redis`
- 配置文件已存在 Redis 连接项：`backend/src/main/resources/application.yml`
- Redis 序列化配置已存在：`backend/src/main/java/com/jianwei/supervision/config/RedisConfig.java`
- 健康检查接口已存在：`GET /api/health/redis`

### 1.2 项目现在“真正业务上有用 Redis 吗”
严格说：**还没有真正落地到核心业务里**。

目前 Redis 只用于：
- 连接测试
- 健康检查
- 预留基础设施

也就是说：
- 你已经“接上了 Redis 能力”
- 但还没有把 Redis 真正用在登录态、在线状态、通知未读数、实时预警流这些业务上

---

## 2. 当前代码里 Redis 在哪里

### 2.1 依赖
文件：`backend/pom.xml`

已经引入：

- `spring-boot-starter-data-redis`

这说明 Spring Boot 已经具备 RedisTemplate / StringRedisTemplate 能力。

### 2.2 配置
文件：`backend/src/main/resources/application.yml`

当前配置：

- host: `127.0.0.1`
- port: `6379`
- database: `0`
- timeout: `3000ms`

说明：
- 你的后端默认会去连本机 6379 端口的 Redis
- 如果你本地没启动 Redis，后端调用 Redis 相关能力时就会失败

### 2.3 RedisTemplate 配置
文件：`backend/src/main/java/com/jianwei/supervision/config/RedisConfig.java`

当前你已经定义了：
- `RedisTemplate<String, Object>`

序列化策略：
- key: `StringRedisSerializer`
- hashKey: `StringRedisSerializer`
- value/hashValue: `GenericJackson2JsonRedisSerializer`

这意味着：
- Redis key 会以字符串形式存储
- value 可以直接存 Java 对象并转 JSON

### 2.4 健康检查
文件：`backend/src/main/java/com/jianwei/supervision/controller/HealthController.java`

你现在已经有：
- `GET /api/health/ping`
- `GET /api/health/redis`

其中 `/api/health/redis` 会：
1. 写一个测试 key
2. 再读回来
3. 返回 TTL

这就是你当前验证 Redis 是否连通的最直接方式。

---

## 3. 这个项目哪些地方要用 Redis

下面按“必须优先用”和“适合用但不是第一优先级”来分。

---

## 4. 第一优先级：建议必须使用 Redis 的地方

这些地方最适合先做，而且能直接服务你现在的前端。

### 4.1 登录态 / Token 会话管理

#### 为什么要用
你现在后端有登录接口，后面一定会有：
- token 存活校验
- 退出登录立即失效
- 多端登录控制

这些都很适合放 Redis。

#### 推荐用途
- 记录 token 是否有效
- 记录一个用户当前有哪些 token
- 做 token 黑名单

#### 推荐 Key
- `jw:auth:token:{userId}:{token}`
- `jw:auth:user_tokens:{userId}`
- `jw:auth:blacklist:{token}`

#### 推荐 TTL
- 7 天或与你的 JWT 有效期一致

#### 使用场景
- 登录成功：写 token
- 校验请求：检查 token 是否存在/是否在黑名单
- 退出登录：把 token 拉黑

---

### 4.2 铃铛未读数缓存

#### 为什么要用
你的前端铃铛需要：
- 显示未读红点
- 显示未读数量
- 点击已读后立即减少

这个数据如果每次都全查 MySQL，也能做，但频率高、没必要。

#### 推荐用途
- 缓存用户未读数量
- 标记已读后同步更新

#### 推荐 Key
- `jw:notify:unread_count:{userId}`

#### 数据来源
数据库主表仍然是：
- `sys_notification`
- `sys_notification_read`

Redis 只是缓存：
- 用户未读数
- 可选：最近 20 条消息列表缓存

#### 使用场景
- 打开页面：先查 Redis 未读数
- 没命中再查数据库并回填 Redis
- 标记已读：先更新数据库，再更新 Redis

---

### 4.3 驾驶员在线状态 / 心跳

#### 为什么要用
你的页面里有：
- `isOnline`
- 在线驾驶员数量
- 监控总览在线状态

这类“在线态”不应该只存数据库，Redis 更适合。

#### 推荐用途
- 驾驶员/设备上报心跳
- 后端判断 60~90 秒内是否在线

#### 推荐 Key
- `jw:online:driver:{driverId}`
- `jw:online:drivers`

#### 推荐结构
- 单个驾驶员最近心跳：String
- 全量在线驾驶员：ZSet

#### TTL
- 90 秒

#### 使用场景
- 驾驶员端定时上报心跳
- 管理员端监控页直接查 Redis 判断在线

---

### 4.4 实时预警流 / 实时滚动消息

#### 为什么要用
你的项目核心就是驾驶行为监管。
后面如果有：
- 疲劳驾驶实时告警
- 分心驾驶实时告警
- 实时监控卡片滚动

这种“高频短时数据”非常适合 Redis。

#### 推荐用途
- 缓存最近实时预警流
- 快速给首页、监控页展示
- 短时间去重

#### 推荐 Key
- `jw:alert:stream:global`
- `jw:alert:stream:driver:{driverId}`
- `jw:alert:dedup:{driverId}:{behaviorType}`

#### 使用场景
- AI/设备上报新预警
- 先入 Redis 流
- 再异步/同步落 MySQL
- 首页实时预警直接从 Redis 读最近记录

---

## 5. 第二优先级：适合使用 Redis 的地方

### 5.1 首页统计缓存
例如：
- 在线驾驶员数
- 今日预警数
- 平均安全分
- 待处理申诉数

这些统计如果每次都实时聚合数据库，成本高。

推荐 Key：
- `jw:dashboard:kpi:today`
- `jw:dashboard:trend:score:30d`

推荐 TTL：
- 30 秒 ~ 5 分钟

---

### 5.2 登录限流 / 防刷
适合：
- 登录接口防爆破
- 申请接口防刷
- 验证码发送限制

推荐 Key：
- `jw:rate:login:ip:{ip}`
- `jw:rate:login:user:{username}`
- `jw:rate:apply:email:{email}`

---

### 5.3 验证码 / 临时校验码
如果后面你要做：
- 邮箱验证码
- 短信验证码
- 重置密码验证码

这些都非常适合 Redis。

推荐 Key：
- `jw:verify:email:{email}`
- `jw:verify:reset_pwd:{email}`

TTL：
- 5 分钟

---

### 5.4 文件上传后的短时处理状态
例如：
- 月报生成中
- 安全画像计算中
- 视频转码中

如果只是短时间轮询状态，Redis 很合适。

推荐 Key：
- `jw:job:profile:{driverId}`
- `jw:job:report:{driverId}:{month}`

---

## 6. 哪些地方不要用 Redis 代替数据库

Redis 在你这个项目里不是主存储，只做：
- 缓存
- 会话
- 在线态
- 实时态
- 短时状态

### 不建议只存 Redis 的数据
这些最终都要落 MySQL：
- 驾驶员档案
- 违规记录
- 申诉记录
- 电子档案材料
- 月报
- 安全画像汇总结果
- 系统通知主体内容

原则：
- **MySQL 是主数据源**
- **Redis 是辅助层**

---

## 7. 推荐的 Redis Key 设计

统一前缀：

```text
jw:
```

推荐格式：

```text
jw:{模块}:{子模块}:{业务主键}
```

### 推荐清单

#### 鉴权
- `jw:auth:token:{userId}:{token}`
- `jw:auth:user_tokens:{userId}`
- `jw:auth:blacklist:{token}`

#### 通知
- `jw:notify:unread_count:{userId}`
- `jw:notify:list:{userId}:{page}`

#### 在线状态
- `jw:online:driver:{driverId}`
- `jw:online:drivers`

#### 实时预警
- `jw:alert:stream:global`
- `jw:alert:stream:driver:{driverId}`
- `jw:alert:dedup:{driverId}:{behaviorType}`

#### 统计
- `jw:dashboard:kpi:today`
- `jw:dashboard:trend:score:30d`

#### 限流
- `jw:rate:login:ip:{ip}`
- `jw:rate:login:user:{username}`

#### 验证码
- `jw:verify:email:{email}`

---

## 8. 你本地怎么连接 Redis

### 8.1 先确认是否安装 Redis
在终端运行：

```bash
redis-server --version
```

如果能看到版本号，说明已安装。

### 8.2 如果你用 Homebrew
安装：

```bash
brew install redis
```

启动：

```bash
brew services start redis
```

停止：

```bash
brew services stop redis
```

查看状态：

```bash
brew services list
```

### 8.3 默认连接配置
你当前后端配置文件里默认是：

- host: `127.0.0.1`
- port: `6379`
- db: `0`

所以最简单就是本机启动一个默认 Redis 实例。

---

## 9. 怎么验证 Redis 已经连上

### 方法 1：命令行 ping

```bash
redis-cli ping
```

如果返回：

```bash
PONG
```

说明 Redis 服务正常。

### 方法 2：调后端健康接口
启动后端后访问：

```text
GET /api/health/redis
```

如果返回成功，并且能看到：
- key
- value
- ttlSeconds

说明：
- Spring Boot 已成功连接 Redis
- 读写都正常

---

## 10. 后端代码里怎么使用 Redis

你当前已经有两种能力：

### 10.1 `StringRedisTemplate`
适合：
- 字符串
- 计数器
- 简单键值
- 验证码
- 限流

示例：

```java
@Autowired
private StringRedisTemplate stringRedisTemplate;

public void saveVerifyCode(String email, String code) {
    stringRedisTemplate.opsForValue().set(
        "jw:verify:email:" + email,
        code,
        5,
        TimeUnit.MINUTES
    );
}
```

### 10.2 `RedisTemplate<String, Object>`
适合：
- Java 对象
- Hash / List / Set / ZSet
- 复杂缓存

示例：

```java
@Autowired
private RedisTemplate<String, Object> redisTemplate;

public void cacheUnreadCount(Long userId, Integer count) {
    redisTemplate.opsForValue().set(
        "jw:notify:unread_count:" + userId,
        count,
        10,
        TimeUnit.MINUTES
    );
}
```

---

## 11. 推荐在你项目里的落地顺序

### 第一阶段：最应该先做
1. Token / 登录态
2. 铃铛未读数
3. 驾驶员在线状态
4. 登录限流

### 第二阶段：业务增强
1. 实时预警流
2. 首页聚合缓存
3. 验证码

### 第三阶段：进一步优化
1. 月报生成状态缓存
2. 安全画像任务状态缓存
3. 热门查询缓存

---

## 12. 推荐的使用原则

### 原则 1：数据库为准
所有核心业务最终以 MySQL 为准。

### 原则 2：先写库，再改缓存
一般业务写入顺序建议：
1. 先写 MySQL
2. 再更新 Redis 或删除旧缓存

### 原则 3：Redis 数据必须有 TTL
尤其是：
- 在线状态
- 验证码
- 实时流
- 限流计数器

否则很容易堆积脏数据。

### 原则 4：不要把 Redis 当成永久数据仓库
Redis 断电、清空、过期都可能导致数据消失。

---

## 13. 你这个项目现在最需要的 Redis 落地点

如果按你当前前端和后端阶段，我建议明确为：

### 必做
- 登录 token / 黑名单
- 铃铛未读数缓存
- 驾驶员在线状态

### 很快就会做
- 实时预警流
- 首页 KPI 缓存

### 后面再做
- 验证码
- 限流
- 异步任务状态

---

## 14. 当前项目状态总结

### 已完成
- Redis 依赖已引入
- Redis 配置已存在
- RedisTemplate 已配置
- 健康检查接口已存在

### 未完成
- 业务 token 存储未接入 Redis
- 铃铛未读数未接入 Redis
- 驾驶员在线状态未接入 Redis
- 实时预警流未接入 Redis
- 首页统计缓存未接入 Redis

所以你现在的准确状态是：

**“项目已经具备 Redis 能力，但还没在核心业务里真正用起来。”**

---

## 15. 后续开发建议

在你这个项目里，Redis 最推荐先接入的代码模块顺序：

1. `auth` 模块：token、黑名单、限流
2. `notification` 模块：未读数缓存
3. `monitor` 模块：在线状态、实时预警流
4. `dashboard` 模块：聚合统计缓存

如果你下一步开始做后端代码，我建议我先帮你把：

- JWT + Redis token 管理
- 通知未读数缓存

这两块先落地。
