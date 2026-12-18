# 见微 · 驾驶行为实时识别与可视化监管系统

## 项目介绍

见微是一套面向道路运输企业的驾驶安全监管系统。车辆分散在不同线路上，监管员很难同时关注每名驾驶员的状态。行程结束后，从几小时的录像中查找一次短暂的分心行为也很耗时。

见微通过手机摄像头采集驾驶画面，实时识别疲劳驾驶、分心驾驶和情绪异常。以疲劳驾驶为例，系统结合闭眼时长、打哈欠频率和头部姿态判断驾驶员的状态。达到预警条件时，手机会播放语音提醒。系统同时记录风险事件发生的时间，方便监管员直接回看相应片段。

驾驶员通过 **手机 H5 端** 开启行程，也可以在微信小程序中查询行程、违规记录和个人月报。企业监管员通过 **PC 端** 查看多路实时画面、处理申诉和分析驾驶安全情况。超级管理员负责平台账号管理与监管员注册审核。

## 功能模块

| 模块 | 主要功能 |
| --- | --- |
| 账号与认证 | 用户登录后进入对应的工作页面，可维护个人信息、修改密码。监管员可通过邮箱提交注册申请。 |
| 用户管理 | 超级管理员查看平台用户统计，审核监管员注册申请，维护用户信息和账号状态。 |
| 历史回放 | 按驾驶员和时间筛选行程，查看行程详情，选择违规事件后跳转至对应的录像片段。 |
| 实时监控 | 监管员可在单人画面与多路监控之间切换。系统识别风险、播放语音提醒并计算行程安全得分。 |
| 安全报告 | 监管员生成并发布驾驶员个人月报，按时间范围汇总和导出车队安全报告。驾驶员可查阅本人的月报。 |
| 智能新闻 | 按主题检索交通资讯，生成新闻摘要和行业报告，支持驾驶安全问答及历史会话查询。 |
| 违规管理 | 监管员可检索、补登和撤销违规记录。驾驶员可针对具体记录提交申诉并查看审核结果。 |
| 公告与提醒 | 超级管理员和监管员分别发布平台公告和企业公告，用户可筛选公告、查收个人提醒并查看已读状态。 |
| 驾驶员管理 | 监管员为驾驶员建立档案，维护基本信息和证件资料，启用或禁用驾驶员账号。 |

## 系统总体架构

[![见微系统总体架构图，包含展示层、应用服务层、算法服务层、数据访问层及第三方服务](docs/readme/architecture.png)](docs/readme/architecture.png)

PC 端和 H5 端采用 Vue 3 与 TypeScript 开发。驾驶员开启行程后，手机通过腾讯云 TRTC 向监管端传输实时视频，同时定时采集图像，由 Spring Boot 转交给 FastAPI 识别服务。视频传输和图像识别独立进行，监管员查看画面时无需等待识别结果。

识别服务利用 MediaPipe 提取面部关键点，通过 YOLOv8n 检测吸烟等分心行为，结合 EfficientFace 分析面部表情。业务服务将风险事件与行程关联，保存到 MySQL，供录像回放、申诉复核和安全报告使用。

## 第三方 API 配置

**只在电脑上运行时**，登录、驾驶员档案、行程计分和本地视频帧识别都可以在本机完成。识别服务使用随项目提供的模型权重，语音提醒使用项目中的音频文件和浏览器语音合成。

**用手机采集画面时**，H5 页面需要可信的 HTTPS 连接和摄像头权限。手机可以独立抽帧识别。监管员要在 PC 端实时观看画面，还需配置腾讯云 TRTC。需要查询云端录像时，再开通录制并配置云点播。

下表中的变量由 [Spring Boot 后端配置](backend/src/main/resources/application.yml) 读取。在启动后端的终端中设置环境变量，或填入 IDEA 的后端运行配置，修改后重启后端。密钥仅保存在服务端，前端和小程序通过业务接口获取所需信息。

### 视频监控与回放

| 功能 | 开通与配置入口 | 后端环境变量 |
| --- | --- | --- |
| 手机推流、PC 端实时监控 | [腾讯云实时音视频](https://cloud.tencent.com/product/trtc) · [应用管理](https://console.cloud.tencent.com/trtc/app) | `TRTC_SDK_APP_ID` 和 `TRTC_SDK_SECRET_KEY`，取自同一个应用 |
| 历史行程的云端录像查询 | [云端录制与回放](https://cloud.tencent.com/document/practice/647/76497) · [云点播](https://console.cloud.tencent.com/vod) · [访问密钥](https://console.cloud.tencent.com/cam/capi) | `VOD_ENABLED=true`、`VOD_SECRET_ID`、`VOD_SECRET_KEY` |

实时监控和录像存储需要分别配置。要在行程结束后回看云端录像，需先将 TRTC 的录制文件保存到云点播，并给后端使用的账号授予 [SearchMedia 查询权限](https://cloud.tencent.com/document/product/266/31813)。云点播使用腾讯云访问密钥，TRTC 使用应用的 SDK 密钥。

### 安全报告与智能新闻

| 功能 | 开通与配置入口 | 后端环境变量 |
| --- | --- | --- |
| 个人月报、车队安全报告 | [智谱开放平台 API Key](https://bigmodel.cn/usercenter/proj-mgmt/apikeys) · [接入说明](https://docs.bigmodel.cn/cn/guide/start/quick-start) | `GLM_ENABLED=true`、`GLM_API_KEY` |
| 个人月报的其他模型 | [阿里云百炼北京地域 API Key](https://bailian.console.aliyun.com/cn-beijing/model/settings/api-key) · [配置说明](https://help.aliyun.com/zh/model-studio/get-api-key) | `DASHSCOPE_ENABLED=true`、`DASHSCOPE_API_KEY` |
| 智能新闻、摘要、驾驶安全问答 | [腾讯云智能体开发平台](https://lke.cloud.tencent.com/lke/) · [应用接入说明](https://cloud.tencent.com/document/product/1759/105561) | `ADP_ENABLED=true`、`ADP_APP_KEY`，填写已发布应用的 AppKey |

- **个人月报**默认使用 `GLM-4.7-Flash`。选择 `qwen-plus`、`deepseek-v4-pro` 或 `kimi-k2-thinking` 时，后端调用阿里云百炼。按选用的模型配置对应平台，并确认账号已开通该模型。
- **车队安全报告**由后端调用智谱接口，建议选择 `GLM-4.7-Flash`。接口未启用或调用失败时，页面会展示根据行程统计生成的备用内容。
- **智能新闻**使用已发布的智能体应用。后端默认请求 `/v1/qbot/chat/sse`，地址由 `ADP_BASE_URL` 和 `ADP_WORKFLOW_PATH` 指定。腾讯云在[原接口文档](https://cloud.tencent.com/document/product/1759/105561)中公告该接口将于 2026 年 12 月 31 日下线。新接入时请按[新版对话接口](https://cloud.tencent.com/document/product/1759/129202)核对请求参数和流式响应格式。

### 邮件和短信

| 功能 | 开通与配置入口 | 后端环境变量 |
| --- | --- | --- |
| 监管员注册验证码、申请通知与审核结果 | [QQ 邮箱](https://mail.qq.com/) 的账号设置中开启 SMTP 服务，生成授权码 | `JW_MAIL_USER` 填发件邮箱，`JW_MAIL_PASSWORD` 填 SMTP 授权码。需要接收新申请提醒时另设 `JW_MAIL_NOTIFY_TO` |
| 驾驶风险短信 | [阿里云短信控制台](https://dysms.console.aliyun.com/) · [发送短信 API](https://help.aliyun.com/zh/sms/getting-started/use-sms-api) | `ALIYUN_SMS_ENABLED`、`ALIYUN_SMS_ENDPOINT`、`ALIYUN_SMS_ACCESS_KEY_ID`、`ALIYUN_SMS_ACCESS_KEY_SECRET`、`ALIYUN_SMS_SIGN_NAME`、`ALIYUN_SMS_TEMPLATE_CODE` |

邮件默认使用 `smtp.qq.com` 和 SSL 端口 `465`，其他邮箱可通过 `JW_MAIL_HOST` 与 `JW_MAIL_PORT` 指定服务器和端口。

短信功能默认关闭。当前发送模块使用 Bearer 鉴权，阿里云官方 SendSms 接口要求请求签名。直连阿里云时，需先接入官方 SDK 或实现签名，再配置已审核的签名和模板并启用短信。完成适配前保留 `ALIYUN_SMS_ENABLED=false`。

## 运行方法

### 数据库与服务配置

项目采用 MySQL 8、JDK 17 或 21、Maven、Python 3.12 和 Node.js 24。新建空数据库 `jianwei_demo`，在该库中执行 `docs/jianwei.sql`，创建 19 张业务表。数据库连接默认使用本机 3306 端口。Redis 默认地址为 `127.0.0.1:6379`，可通过 `JW_REDIS_HOST`、`JW_REDIS_PORT` 和 `JW_REDIS_PASSWORD` 设置。

环境变量名称可参考 [.env.example](.env.example)。启动后端前，按 `backend/src/main/resources/application.yml` 设置 `JW_DB_USER`、`JW_DB_PASSWORD` 和 `JW_JWT_SECRET`。JWT 签名密钥至少使用 32 字节。数据库地址可通过 `JW_DB_URL` 指定。演示模式还需要设置 `JW_DEMO_PASSWORD`，长度至少为 10 位。空库首次以演示模式启动时，系统会创建超级管理员、监管员和驾驶员三个账号，分别为 `demo_super`、`demo_manager` 和 `demo_driver`。

### 启动应用

在下表所列目录中分别打开终端。首次运行时先安装依赖，再启动对应服务。

| 服务 | 工作目录 | 安装依赖 | 启动命令 |
| --- | --- | --- | --- |
| 识别服务 | `inference-service` | `python -m pip install -r requirements.txt` | `python -m uvicorn app.main:app --host 127.0.0.1 --port 8000` |
| 业务服务 | `backend` | Maven 启动时自动下载 | `mvn spring-boot:run "-Dspring-boot.run.profiles=demo"` |
| PC 端与 H5 端 | 项目根目录 | `npm ci` | `npm run dev` |

启动后可在电脑上打开 [PC 端登录页](http://127.0.0.1:5173/login) 和 [H5 端登录页](http://127.0.0.1:5173/h5/login)。接口调试可打开 [Knife4j](http://127.0.0.1:8080/doc.html)。识别模型权重位于 `inference-service/assets/weights/`。

### 手机端与第三方服务

手机开启行程时，前端需使用手机可访问且证书受信任的 HTTPS 地址。设置 `JW_WEB_HOST`、`JW_HTTPS_CERT` 和 `JW_HTTPS_KEY` 后，在项目根目录运行 `npm run dev:https`，用手机浏览器访问站点的 `/h5/login` 页面并允许使用摄像头。

微信小程序可通过[微信开发者工具](https://developers.weixin.qq.com/miniprogram/dev/devtools/download.html)导入 `WeChatProjects`。在[微信公众平台](https://mp.weixin.qq.com/)查看自己的小程序 AppID，替换 `project.config.json` 中的测试 AppID。在 `miniprogram/config.js` 中设置业务接口与 H5 站点的地址。

### 首页视频

首页默认展示项目中的汽车图片。需要播放背景视频时，将 MP4 文件放在 `public/videos/LandingVideo.mp4`，再启动前端或重新构建。可直接通过 `/login` 和 `/h5/login` 进入系统。

### 测试

离线测试覆盖行程计分、违规处理、录像定位、云端录像匹配、识别规则和客户端状态。各组用例和执行命令见[测试说明](tests/README.md)。
