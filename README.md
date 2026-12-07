# 物业工单通

面向社区物业的**报修与派单系统**。业主扫码报修，客服派单，维修工接单处理，全程状态可追溯；AI 只做语义分类，派单决策由确定性规则完成。

## 技术栈

| 层 | 选型 |
|---|---|
| 后端 | Spring Boot 3.3 · JDK 21 · MyBatis-Plus 3.5.7 · MySQL 8 · Spring Security + JWT |
| 管理后台 | Vue 3 + Vite + Element Plus + Pinia（路径 `/admin`） |
| 移动 H5 | Vue 3 + Vite + Vant 4 + Pinia（路径 `/m`） |
| 智能辅助 | DeepSeek API（仅分类与优先级，不参与派单决策） |
| 消息 | 站内通知 + SSE 实时推送 + 短信兜底 |

## 目录结构

```
物业工单通/
├── backend/                  # Spring Boot 后端
│   ├── src/main/java/com/community/repair/
│   │   ├── controller/       # 参数校验与调用 Service
│   │   ├── service/          # 业务逻辑（状态机、派单）
│   │   ├── mapper/           # MyBatis-Plus Mapper
│   │   ├── entity/  dto/     # 实体与传输对象
│   │   ├── security/         # JWT 过滤器与 UserDetails
│   │   ├── sse/              # SSE 连接登记与心跳
│   │   ├── schedule/         # 定时任务：超时自动确认
│   │   ├── config/           # 安全、MyBatis-Plus 配置
│   │   └── common/           # 统一响应、异常、错误码
│   └── src/main/resources/application.yml
├── admin-web/                # 管理后台：工单中心、派单、时间线
├── mobile-web/               # 移动 H5：报修、我的工单、维修端处理
│   ├── src/api/              # 请求封装
│   ├── src/views/            # 登录 / 报修 / 列表 / 详情
│   ├── src/stores/           # Pinia
│   └── src/utils/            # 图片压缩、状态字典
├── docs/
│   └── database/
│       ├── schema.sql        # 建表脚本
│       └── migrations/       # 增量迁移脚本（已有库升级用）
├── scripts/                  # 本地开发脚本
└── .env.example              # 环境变量模板
```

## 环境要求

- JDK 21、Maven 3.9+、Node 20+（pnpm）
- MySQL 8.0+

> 本机若未全局安装 JDK/Maven，可使用项目内 `.tools/` 目录（不纳入版本库）：
> 见《开发指导》的"本地工具链"一节（该文档随毕业材料一并存档，不在仓库内）。

## 快速开始

### 0. 一键启动（推荐）

```powershell
.\scripts\start-all.cmd
```

依次拉起 MySQL、后端、前端静态服务，已在运行的会跳过，最后打印访问地址。日志在 `.tools\logs\`。

启动后：

- 移动端 <http://127.0.0.1:5180/m/>
- 管理后台 <http://127.0.0.1:5180/admin/>

> 本机数据库用的是 phpstudy 的 MySQL 8.0.12，端口 **3310**（3306 被 phpstudy 的 `MySQLa` 占用）。
> 端口在 `.env` 的 `DB_PORT` 里配置，脚本和前端都不写死。

### 1. 建库建表

```bash
mysql -uroot -p < docs/database/schema.sql
```

### 2. 配置环境变量

```powershell
Copy-Item .env.example .env
# 编辑 .env，至少填写 DB_PASSWORD
```

### 3. 启动后端

```powershell
.\scripts\dev-backend.ps1
```

访问 <http://localhost:8080/api/health>，返回 `{"code":0,"message":"ok","data":{"status":"ok","db":"up"}}` 即表示服务与数据库均正常。

### 4. 登录

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"123456"}'
```

### 5. 启动移动端

```powershell
cd mobile-web
npm install
npm run dev
```

打开 <http://localhost:5174/m/>，用 `owner1 / 123456` 登录。

扫码报修的入口形如 <http://localhost:5174/m/report?point=B3-1201>，`point` 会自动拆成楼栋与房号。

### 6. 启动管理后台

```powershell
cd admin-web
npm install
npm run dev
```

打开 <http://localhost:5175/admin/>，用 `admin / 123456` 登录（业主账号会被拒绝）。

管理后台可以做：多条件筛选、分页、查看详情与时间线、派单/转派、代确认、催办、备注、作废。

## 实施进度

| 阶段 | 内容 | 状态 |
|---|---|---|
| P0 | 仓库骨架、建表脚本、开发文档 | ✅ |
| P1 | 后端骨架、健康检查、JWT 登录与角色鉴权 | ✅ |
| P2 | 工单核心：schema v2、六态状态机、流转日志、派单/接单/完工/确认 | ✅ |
| P3 | 移动 H5：扫码报修、图片压缩上传、我的工单、维修端接单/完工/确认/返修 | ✅ |
| P4 | 管理后台：工单中心（列表、筛选、详情、时间线、派单） | ✅ |
| P5 | 评价与回访 | ✅ |
| P6 | 消息推送：站内通知 + SSE + 短信兜底 | ✅ |
| P7 | 自动派单规则 + DeepSeek 智能分类 | ✅ |
| P7b | 客服工作台看板 | ⬜ |
| P8 | 统计看板（报修量、超时率、响应/完工时长、评价分布） | ⬜ |
| P9 | 账号与基础配置：员工/业主账号、手机号登录、楼栋/工种字典 | ✅ |
| P10 | 二维码批量生成（按房号 / 自定义点位，ZIP 导出） | ✅ |
| P11 | 收费（简版）、值班表、消息模板 | ⬜ |
| P12 | 部署（Nginx + HTTPS） | ⬜ |

## 设计要点

- **流程状态与费用状态解耦**：`tickets.status` 管流程，`tickets.fee_status` 管费用，避免维修中追加费用时状态机卡死。
- **状态机校验在 Service 层**：非法流转直接抛业务异常，不落到数据库再回滚。
- **AI 不决策**：模型输出 `{category, priority, skill}`，派单由规则完成（技能匹配 + 负载最低），解析失败自动回退人工派单。
- **SSE 鉴权用查询参数**：`EventSource` 无法设置请求头，故 `/sse/**` 接受 `?token=`，后端校验 JWT 后取用户，杜绝用 `uid` 参数伪造。
- **完工必须留影像**：维修工提交完工时至少上传 1 张照片（最多 6 张），存入 `finish_media_urls`，业主确认和后台详情都能看到；返修后重新提交需重新拍照。报修时的照片存 `media_urls`，两组互不覆盖。
- **评价与流程解耦**：工单 `COMPLETED` 后业主评价一次，三维评分（响应/质量/态度）写入 `reviews`，不新增状态位；综合分 ≤ 2 自动进入回访队列，客服回访后关闭。
- **超时自动确认**：`VERIFYING` 超过 `AUTO_CONFIRM_HOURS`（默认 72 小时）未确认，定时任务自动归档并写系统日志，避免工单永久悬挂；管理端也可手动触发。
- **通知三层**：所有状态节点写 `notifications` 表（未读角标），在线时通过 SSE 实时推送，派单和待确认两个关键节点走短信兜底（`app.sms.enabled` 默认关闭，仅日志记录）。

## 评价、通知与超时确认

- 业主确认完工后，可在工单详情直接评价（响应速度 / 维修质量 / 服务态度 + 文字）；综合分 ≤ 2 进入管理端「评价与回访」，客服填写回访结果后自动关闭。
- 状态变更会给相关人写站内通知：移动端「我的工单」右上角铃铛显示未读，管理端右上角铃铛；页面打开时通过 SSE 实时推送。
- 待确认超过 `AUTO_CONFIRM_HOURS`（默认 72 小时）自动归档；管理端 `POST /api/tickets/auto-confirm` 可手动触发一次。

已有数据库升级（增量、可重复执行）：

```bash
mysql -uroot -p community_repair < docs/database/migrations/20261130_p5_p6.sql
```

短信兜底默认只在日志记录（`SMS_ENABLED=false`），接入阿里云/腾讯云时替换 `SmsService` 内的发送实现即可。

## 账号与主数据

- 管理端「账号管理」：创建员工（客服/社区/维修工）与业主账号，编辑资料、重置密码、停用/启用；维修工有未完成工单时禁止停用，需先转派。
- 停用立即生效：JWT 校验时回查账号状态，已登录的旧令牌下一次请求即被拒绝。
- 登录支持**用户名或手机号**；业主可在移动端「手机号注册」自助注册并绑定楼栋/单元/房号。
- 「基础配置」维护楼栋、单元、工种、问题类型字典；报修页与管理端筛选读取同一份配置。
- 密码策略：新密码需 **8-32 位且同时包含字母和数字**；管理端重置密码留空时默认 `Wx123456`。既有测试账号 `123456` 仍可登录。
- 登录保护：同一 IP + 账号连续 5 次失败锁定 5 分钟；注册按 IP 限流（默认 10 次/小时），可通过 `.env` 的 `LOGIN_*` / `REGISTER_*` 调整。
- 改密后旧 JWT 立即失效（令牌携带密码指纹）；`JWT_EXPIRE_MINUTES` 默认 480 分钟。
- 已有数据库升级：

```bash
mysql -uroot -p community_repair < docs/database/migrations/20261130_accounts_dict.sql
```

## 自动派单与 AI 智能分类

建单后的处理流水线（异步，不阻塞业主提交）：

1. 读取字典中的工种/问题类型与在岗维修工技能，调用 DeepSeek 输出结构化 JSON；
2. AI 只补全**为空**的分类/问题类型，优先级只升不降；任何超时、非 2xx、JSON 异常都回退人工；
3. 规则派单：按技能匹配（含“水电/水工”别名归一），在匹配的维修工里选**当前在手工单最少**的一位；
4. 没有匹配技能时保持待派单，客服手工会收到新工单通知。

- 开关：「基础配置」页可切换自动派单、AI 分类；不配置 `DEEPSEEK_API_KEY` 时 AI 自动停用，规则派单照常。
- 手动入口：工单详情里可「智能分类」「自动派单」，便于补跑或人工触发。
- 时间线会记录 `智能分类` 与 `自动派单`（操作人显示“系统”），便于追溯。

```bash
# .env
DEEPSEEK_API_KEY=sk-...
DEEPSEEK_BASE_URL=https://api.deepseek.com
DEEPSEEK_MODEL=deepseek-chat
```

已有数据库升级（新增 system_settings 开关表）：

```bash
mysql -uroot -p community_repair < docs/database/migrations/20261130_settings_auto_ai.sql
```

## 二维码批量生成

- 管理端「点位二维码」支持两种方式：按楼栋/单元/房号批量（支持 `1201-1206` 区间），或自定义点位；
- 生成内容为 `QR_BASE_URL/m/report?point=<点位码>`，下载 ZIP 内含 PNG 与 `index.csv`，可直接打印张贴；
- 单次最多 300 个，可先预览首个二维码再批量下载。

## 2026-12-01 缺陷修复

针对全面测试报告中的 23 个问题完成修复，核心变更：

- **派单竞态**：自动派单改为条件更新（仅未指派时写入），不再覆盖人工派单。
- **退回解绑**：退回/返修/转派改用显式 `UPDATE ... SET NULL`，指派与时间戳真正清空；编辑账号可清空技能、楼栋等字段。
- **登录体验**：移动端 401 不再静默，登录失败、注册失败均有明确提示。
- **输入校验**：业主报修必须填写楼栋/房号；具体位置限 200 字；电话格式校验；建单图片仅允许 `/uploads/` 且最多 3 张；业主不能自选“高”优先级。
- **错误处理**：非法 ID/分页/状态/HTTP 方法/缺失文件分别返回 400/405/404，错误文案改为中文；越权查看统一 404。
- **安全加固**：登录/注册限流；上传校验文件魔数；新增 CSP、Referrer-Policy、Permissions-Policy；改密吊销旧令牌；密码强度与默认密码调整。
- **窄屏与性能**：管理后台 ≤900px 折叠为抽屉菜单；H5 最大宽度 640px；静态资源 gzip + 哈希长缓存；Element Plus 拆分为独立 vendor chunk。
- 服务端配置新增 `LOGIN_*`、`REGISTER_*`，前端构建为 `mobile-web/dist`、`admin-web/dist`。

## 文档

- [数据库结构](docs/database/schema.sql)
