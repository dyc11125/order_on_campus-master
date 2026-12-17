# 校园点餐系统 Order On Campus

[![CI](https://github.com/dyc11125/order_on_campus-master/actions/workflows/ci.yml/badge.svg)](https://github.com/dyc11125/order_on_campus-master/actions/workflows/ci.yml)

一个前后端分离的校园食堂点餐平台：学生在线点餐取号，食堂管理员维护菜品与订单，系统管理员做全局管控。

在基础订餐功能之上，本项目重点做了几条**"能讲清楚为什么这么做"**的主线：

| 方向 | 做了什么 | 解决什么问题 |
|------|----------|--------------|
| **秒杀抢购** | Redis Lua 原子预扣 + MQ 异步落库 + 三处兜底回补 | 瞬时高并发不打穿数据库，且**宁可少卖、绝不超卖** |
| **真实支付** | 支付宝沙箱电脑网站支付（异步通知 / 主动查询双轨兜底） | 替换掉原项目"调用方说付了就付了"的模拟支付接口 |
| **一致性自查** | 定时对秒杀链路做三口径对账，账目不平立刻暴露 | 回补失败、双重取消这类**静默故障**，此前没有任何地方会报 |
| **评分与榜单** | 贝叶斯评分快照 + 周榜快照 + 前 3 固定 / 4–10 轮换 | 把评价变成可解释、可比较、可追溯的分 |
| **投诉与信任卡** | 工单、食安平台判定、惩罚入分、信任卡 | 让「放心点餐」有规则；申诉流程已有设计稿 |
| **备餐建议** | 近 28 天日总量 p50/p90 + 模型建议 + 失败降级 | 把历史订单变成可执行的备餐量 |

> 项目来源：本项目基于开源仓库 [order_on_campus](https://gitee.com/zhangguohua0411/order_on_campus)（作者 zhangguohua0411）二次开发；如原作者认为有不妥，请联系我，我会立即删除。

---

## 一、核心功能

### 学生端

- 浏览各食堂 / 窗口菜单：分类筛选（后端条件查询）、关键词搜索（前端本地过滤），库存不足自动标记「已售罄」
- 购物车下单 → 选择取餐时段 → 生成当日取餐号（窗口号映射字母 + 当日自增序号，Redis `INCR` 保证并发唯一）
- **支付宝沙箱支付**：整页跳转真实收银台，回跳结果页后自动同步订单状态
- 订单全流程状态跟踪 + WebSocket 实时推送
- **限时抢购**：每日限量特价套餐，一人一单，异步落库
- 取餐后对菜品 / 窗口评分与文字评价
- **本周榜单**：全站榜 / 各食堂榜，前 3 名固定、第 4–10 名按 ISO 周轮换
- **档口信任卡**：评分、准时率、近 30 天成立投诉、平均处理时长、食品经营许可
- **投诉本单**：已制作完成 / 已取餐订单可提交投诉；食品安全类由平台判定

### 食堂管理员端

- 菜品管理：上架 / 下架 / 改价 / 改库存 / 上传图片
- 订单管理：按状态推进「开始制作 → 制作完成 → 确认取餐」
- 秒杀活动管理：创建、预热、编辑、停用
- 查看并回复评价；日订单量、热门菜品排行、时段分布统计
- **投诉工单**：按本食堂范围查看与处理；食安类会被业务码 403 拒绝（仅平台可判定）
- **备餐建议**：选窗口和日期，生成 p50 / p90 与可执行建议

### 系统管理员端

- 食堂 / 窗口 / 用户管理，全局订单查询与趋势统计
- **平台投诉工单**：处理食品安全类投诉
- **平台运维**：手动重算今日评分、重建本周榜单
- **平台备餐建议**：可查询任意窗口

---

## 二、技术栈

### 后端

| 技术 | 版本 | 用途 |
|------|------|------|
| Spring Boot | 3.5.15 | 核心框架 |
| MyBatis-Plus | 3.5.14 | ORM、分页 |
| MySQL | 8.0 | 关系型数据库（**14 张表**：种子 10 张 + 平台化迁移 4 张） |
| Redis | 7 | 秒杀库存预扣、一人一单占位、Sa-Token 会话 |
| RabbitMQ | 3.13 | 秒杀异步下单、订单超时延迟队列 |
| Sa-Token | 1.45.0 | 登录认证与三级角色权限 |
| Druid | 1.2.27 | 数据库连接池 + 监控面板 |
| Alipay SDK | 4.40.1044.ALL | 支付宝沙箱电脑网站支付 |
| SpringDoc OpenAPI | 2.8.6 | 接口文档（Swagger UI） |
| JUnit 5 | — | 纯逻辑单测（25 个） |
| GitHub Actions | — | 每次 push / PR 自动跑 `./mvnw -B test` |
| DeepSeek（OpenAI 兼容 HTTP） | — | 备餐建议的文本生成；失败自动降级 |

### 前端

| 技术 | 版本 | 用途 |
|------|------|------|
| Vue | 3.5 | 组合式 API |
| Vite | 8.0 | 构建工具（`/api`、`/ws` 代理到 8099） |
| Naive UI | 2.44 | 组件库 |
| Vue Router | 4.6 | 路由与角色守卫 |
| Pinia | 3.0 | 状态管理 |
| Axios | 1.11 | HTTP 客户端（统一响应拦截） |

---

## 三、关键设计

### 1. 秒杀抢购：Redis 预扣 + MQ 异步落库

```
用户点击抢购
   ↓
Lua 脚本（单命令原子执行）: 查库存 → SET 一人一单占位(NX) → DECR 库存
   ↓ 成功
投递 MQ 消息 → 立即返回「抢购成功，订单生成中」
   ↓ 消费者匀速落库
走普通下单链路（秒杀价覆盖、原子扣菜品库存、生成订单号/取餐号）
   ↓ 失败（库存不足 / 唯一索引冲突）
回补 Redis 库存 + 释放占位（三处回补，见下）
```

几个刻意的选择：

- **库存提前搬到 Redis**：MySQL 在几百并发 `UPDATE` 同一行时会行锁排队；Redis 单线程 + 内存，判断和扣减都在内存里完成
- **一个 Lua 脚本同时解决「防超卖」和「一人一单」**，异常路径零副作用
- **一人一单的 DB 兜底**：唯一索引 `(seckill_activity_id, user_id, seckill_active)`，其中 `seckill_active` 是生成列——订单取消后自动变 NULL、槽位释放，**支持取消后重抢**
- **三处回补**：秒杀落库失败、用户主动取消、订单超时取消；「只回补 Redis」和「同时回补 DB 已售」是两个不同语义的方法，不混用
- **限流**：信号量快速失败；超时订单由 RabbitMQ 延迟队列自动取消（窗口 15 分钟）

### 2. 支付：支付宝沙箱电脑网站支付

原项目的支付是「调用方说付了就付了」——登录后调一下接口就能把任意订单刷成已支付。改造后：

- **发起支付**：服务端生成收银台表单，前端整页跳到支付宝沙箱
- **双轨同步**：`notify` 异步通知（RSA2 验签 + `app_id` 校验 + 金额逐位比对 + 幂等）与主动查询 `sync`。本机没有公网地址，收不到异步通知，所以回跳页调 `sync` 反查真实交易状态
- **重复点击支付**：先 `query` 看有没有未付款交易，有就先 `close` 再重建
- **补单检查**：超时取消是全项目唯一会物理删除订单的地方，删单前先反查支付宝，避免「钱收了、单没了」
- **超时关单**：取消订单时同步关闭支付宝侧交易，并让延迟队列 TTL 与 `timeout_express` 口径一致

### 3. 一致性自查：三条判据，只报不修

传统口径「Redis 库存 == DB(库存 − 已售 − **在途消息数**)」在本项目算不出来：`seckill.order.queue` 是所有活动共用的一条队列，在途没有活动级归属。于是换成三条不依赖 MQ 指标的判据：

| 判据 | 内容 | 能抓什么 |
|------|------|----------|
| **A** | `R + P == S`（Redis 库存 + 占位 key 数 == 秒杀配额） | 库存与占位不一致 |
| **B** | `P − O > 0` **持续 ≥ 120 秒** | **回补失败**（占位留下了、订单没落库） |
| **C** | `sold == O`（活动已售 == 实际订单数） | **双重取消** |

巡检**只报不修**（出口是结构化日志）——自动"以 DB 为准"覆盖 Redis 会把在途名额重复发一遍。

### 4. 库存并发

- 普通下单扣库存：`UPDATE t_dish SET stock = stock - ?, sales = sales + ? WHERE id = ? AND stock >= ?`
- 取消订单归还库存同样走原子 SQL。这里踩过一个真实的坑：原先「查出来 +1 再整行写回」在 `@Transactional` + REPEATABLE READ 下会**丢更新**——事务读视图在第一次快照读时固定，而取消流程中间还有两次支付宝 HTTP，两个并发取消互相覆盖，库存单向变少。已改为原子 SQL 并有 A/B 对照实验

### 5. 评分与榜单

**采信口径**（写进 SQL 注释与代码注释）：

- 只统计 `order_id IS NOT NULL` 的评价；`order_id` 为空的窗口级评价只展示、不入榜
- 同一订单多条评价只取最新一条（`ROW_NUMBER() PARTITION BY order_id`）——一单多评是允许的，不去重会被刷分
- 时间衰减：90 天内权重 1.0，90–180 天 0.5，更早 0.2

**贝叶斯分**：

```
bayes = (priorWeight * m + Σ rating*weight) / (priorWeight + Σ weight)
```

- `m` 取「今天之前最新一天」的全站均分；首日无历史快照用 `cold-start-score`
- `priorWeight` 当前为 **20**，`cold-start-score` 为 **3.0**，都在 `application.yml` 的 `app.score.*`，**是可配置的经验值，待真实数据校准**，不是写死的魔法数
- 评分快照每日 03:10 重算；手动重算接口 `POST /api/v1/windows/scores/recalc`（system_admin）

**最终分**：

```
final = 0.85 * bayes + 0.15 * 5 * (1 - penalty)
penalty = min(1, 0.2 * 近30天成立投诉数 + 0.5 * 其中食安成立数)
```

**周榜**：每周一 03:00 生成快照，全站 + 每个食堂各前 10。库里 `rank_no` 存真实名次，`display_order` 只在接口层算：前 3 固定，第 4–10 名按 ISO 周序号在 4..10 内循环平移。已发布周榜不回写历史。

### 6. 投诉与信任卡

- 投诉类型：`food_safety` / `quality` / `timeout` / `service`；状态：0 待处理 / 1 处理中 / 2 成立 / 3 不成立 / 4 已关闭
- **食品安全类只能由 system_admin 判定**；商户提交会被拒绝。返回口径是**HTTP 200 + 业务码 403**（项目统一返回风格，前端按 `res.code` 判断），不是 HTTP 403
- 提交投诉后给商户写 `system` 通知；商户只能看本食堂（含直接分配给自己的窗口）
- **信任卡**：评分、准时率、近 30 天成立投诉、平均处理时长、食品经营许可。缺数据返回 null——全局 Jackson 配了 `non_null`，JSON 中表现为**字段缺失**，前端统一显示「暂无数据」
- **申诉**：只设计、不实现，流程与时限见 [docs/complaint-appeal-design.md](docs/complaint-appeal-design.md)

### 7. 备餐建议

- 取数：近 28 天、`status IN (2,3)`、按**业务日**汇总 `SUM(quantity)`。接口没有时段参数、建议量是「当天备多少」，按时段分组会把不同时段混进同一分布，所以按天汇总
- 计算：升序后取最近秩百分位，`suggestQty = p90`
- `samples < 8`：只返回样本数，`advice=null`、`degraded=false`（数据不足不是降级）
- 模型：`RestClient` 调 DeepSeek（OpenAI 兼容 `/chat/completions`）；超时 / 非 200 / 解析失败 / 空内容 → 仍返回 200、`degraded=true`，不重试
- 不做 Agent：固定三步（取数 → 分位 → 建议），没有分支，做成 Agent 只引入 planner 与多轮状态

---

## 四、压测数据

### 500 并发（早期口径）

JMeter CLI，500 并发抢 50 份，对比「高并发直连 DB 下单」与「Redis Lua + MQ 秒杀」：

| 方案 | 吞吐 | p50 响应 | 超卖 | 成交 |
|------|------|---------|------|------|
| 直连 DB 普通下单 | 347 req/s | 1011 ms | 0 | 50 |
| **Redis Lua + MQ** | **1235 req/s** | **300 ms** | **0** | **50** |

两轮均零超卖、精确成交 50 单（约 3.6 倍）。压测抓出并修掉了两个真实缺陷：并发下单订单号撞唯一索引、Tomcat 默认 200 线程/100 接受队列扛不住 500 并发。

### 200 并发（低配机复测，2026-12-17）

| 指标 | 优化前：DB 直连 | 优化后：Redis Lua + MQ |
|---|---|---|
| 行锁等待 | **199 次 / 累计 29.3 秒** | **0 次 / 0 秒** |
| 丢更新 | **0**（stock 50→0 + sales 50，50 单明细合计 50） | **0**（sold=50，dish 300+50→250+100） |
| 三容器内存峰值 | 546.4 MiB | 548.6 MiB |
| p50 | 1501 ms | 209 ms |
| p90 | 1724 ms | 267 ms |
| p99 | 1790 ms | 298 ms |
| 下单/秒杀相位吞吐 | 111.2 req/s | 649.4 req/s |

> 500 并发约 3.6 倍；200 并发复测 p50/p90 约 6.5–7.2 倍（同机参考）。
> **P99 不作结论**：JMeter、后端、MySQL 挤同一颗 CPU，三方互相干扰；只保留行锁、丢更新、内存三个确定性指标。完整命令与原始 CSV 见 [docs/measured-baseline.md](docs/measured-baseline.md)。

---

## 五、项目结构

```
order_on_campus/
├── Order_On_Campus_backend/                       # 后端（Spring Boot 3 + Maven）
│   ├── mvnw / mvnw.cmd                            # Maven Wrapper（3.9.16）
│   └── src/main/java/com/dyc/ooc/
│       ├── config/                                # 安全、Redis、RabbitMQ、支付宝、Web 配置
│       ├── controller/                            # 18 个 REST 控制器
│       ├── service/ + service/impl/               # 13 个业务接口
│       ├── mapper/                                # MyBatis-Plus Mapper
│       ├── mq/                                    # 秒杀下单消费者、订单超时消费者
│       ├── task/                                  # 秒杀预热、一致性巡检、评分快照/周榜
│       ├── util/                                  # SlotParser、ScoreCalculator、ComplaintPermission
│       ├── websocket/                             # 订单状态实时推送
│       └── resources/
│           ├── lua/                               # seckill.lua / compensate.lua
│           ├── mapper/                            # MyBatis XML
│           └── static/                            # 前端构建产物（单端口部署）
│   └── src/test/java/com/dyc/ooc/                 # 25 个纯逻辑单测
├── Order_On_Campus_fronted/                       # 前端（Vue 3 + Vite）
│   └── src/{api,router,store,views,utils,components}/
├── docs/
│   ├── demo-walkthrough.md                        # 演示手册（prepare → 验收 → restore）
│   ├── measured-baseline.md                       # 三项确定性实测
│   ├── platform-phase1-handoff.md / verified.md   # 平台化一期交接与验证
│   ├── complaint-appeal-design.md                 # 申诉设计（只设计）
│   └── sql/
│       ├── order_on_campus.sql                    # 种子：10 张表 + 演示数据
│       ├── migrate_platform_phase1.sql            # 平台化：4 张表
│       └── demo_orders_*.sql                      # 可还原演示订单
├── scripts/demo-orders.sh                         # prepare / restore 包装
├── jmeter/                                        # 压测脚本与数据
├── deploy/                                        # 部署相关
├── .github/workflows/ci.yml                       # GitHub Actions
└── docker-compose.yml                             # core / app 分档 + 内存限额
```

---

## 六、快速开始

### 环境要求

JDK ≥ 17 · Node.js ≥ 18 · Docker（中间件）。构建统一用后端自带的 **`./mvnw`**（系统 Maven 3.6.1 版本过低，不要用）。

### 1. 起中间件

```bash
docker compose --profile core up -d
# 首次启动会自动执行 docs/sql/order_on_campus.sql（10 张表）
```

平台化的 4 张表需要单独执行一次迁移：

```bash
docker exec -i ooc-mysql mysql -uroot -proot order_on_campus \
  < docs/sql/migrate_platform_phase1.sql
```

### 2. 配置

```bash
cp .env.example .env
```

`.env` 已被 `.gitignore` 忽略。支付宝三项密钥留空也能启动，只是支付接口返回「支付宝未配置」；备餐建议的 `DEEPSEEK_API_KEY` 留空时接口仍返回数值，`advice` 为空、`degraded=true`。

### 3. 启动后端

```bash
cd Order_On_Campus_backend
./mvnw -B -DskipTests package
java -Xms256m -Xmx512m -jar target/Order_On_Campus_backend-0.0.1-SNAPSHOT.jar \
  --spring.profiles.active=local
```

- 服务：http://localhost:8099
- 接口文档：http://localhost:8099/swagger-ui/index.html
- `local` 档位：Tomcat 100 线程 / Druid 8 连接；压测时去掉该 profile

### 4. 启动前端（二选一）

**方式 A：只用后端静态产物**

后端 `static/` 已包含构建后的前端，直接打开 8099 即可。

**方式 B：前端开发模式**

```bash
cd Order_On_Campus_fronted
npm install
npm run dev        # http://localhost:5173，/api 与 /ws 代理到 8099
```

改完前端要同步产物：

```bash
npm run build
# 将 dist/ 同步到 Order_On_Campus_backend/src/main/resources/static/
```

### 5. 测试与 CI

```bash
cd Order_On_Campus_backend
./mvnw -B test     # 25 个纯逻辑单测，不依赖 MySQL/Redis/MQ
```

GitHub Actions 在每次 push / PR 自动执行同一命令；仓库镜像：
https://github.com/dyc11125/order_on_campus-master

### 6. 演示数据（可还原）

```bash
bash scripts/demo-orders.sh prepare   # 14 天 × 2 单，准时率 0.929、备餐 p90=210
bash scripts/demo-orders.sh restore   # 删除全部 DEMO- 订单，重算并重建榜单
```

完整演示路径、前端链接与账号见 [docs/demo-walkthrough.md](docs/demo-walkthrough.md)。

---

## 七、演示账号

**登录页（学生端 / 管理端）都有「演示账号」下拉框，选中即自动填充。**

口令约定：**学生 = `123456`，管理员 = `admin123`**。

| 角色 | 账号 | 说明 |
|------|------|------|
| 学生 | `2024000` | 测试同学，订单 / 评价 / 通知最多 |
| 学生 | `2024001` | 张三，名下有订单 |
| 学生 | `2024002` `2024003` `2024004` | 李四 / 王五 / 赵六 |
| 食堂管理员 | `1020` | 小马，管理食堂 1 |
| 食堂管理员 | `A00001` | 赵师傅，管理食堂 2 |
| 食堂管理员 | `A00002` | 钱师傅，管理食堂 3 |
| 系统管理员 | `1021` | 张华，全局管理 |

**新增页面入口**：

| 页面 | 地址 |
|---|---|
| 学生榜单 | `/rankings` |
| 商户投诉工单 | `/admin/complaints` |
| 商户备餐建议 | `/admin/prep` |
| 平台投诉工单 | `/system/complaints` |
| 平台备餐建议 | `/system/prep` |
| 平台运维（重算 / 重建） | `/system/ops` |

> 多个食堂管理员用于演示「食堂管理员只能看到自己食堂」的权限隔离。
> Druid 监控：http://localhost:8099/druid/ ，账号 `admin` / `admin123`。
> ⚠️ 以上均为本地演示弱口令；部署公网前必须先改掉。

---

## 八、测试与 CI

- 测试目录：`Order_On_Campus_backend/src/test/java/com/dyc/ooc/`
- 25 个用例，全部是**纯逻辑**，不启动 Spring、不连 MySQL/Redis/MQ：
  - `SlotParserTest` 5：正常 / 缺省 / 非法格式 / 跨零点 / 起止相同
  - `ScoreCalculatorTest` 12：贝叶斯、最终分、p50/p90、前 3 固定与 4–10 轮换
  - `ComplaintPermissionTest` 6：食安仅平台、管辖范围、空值安全
  - `PasswordToStringTest` 2：`TUser` / `LoginRequest` 的 `toString` 不含密码
- 本地 `./mvnw -B test` 通常十几秒（首次或重新编译时更久）；GitHub Actions 约 40 秒
- 集成链路（下单、支付、秒杀、投诉）仍靠真实链路 + JMeter 验证，未引入 Testcontainers（4GB 内存预算下会压垮环境）

---

## 九、已知边界与不做的事

写在这里是为了让「代码做到了什么」和「文档说了什么」严格对齐：

- **测试是纯逻辑单测**：不覆盖 Spring 上下文、DB、Redis 的集成行为；集成验证靠真实链路与压测
- **巡检不是监控告警系统**：每 60 秒跑一轮，账目不平写结构化 ERROR 日志，不自动修复、没有告警接收人
- **秒杀消费者是单线程**：现量级靠限流 + 原子扣减兜底
- **不做微信支付 / 退款 / 对账文件**：微信需要商户号与企业资质；`alipay_trade_no` 已留存，是将来对账/退款的基础
- **支付回调需要公网地址**：本机收不到异步通知，本地演示走主动查询兜底
- **申诉只设计未实现**：见 `docs/complaint-appeal-design.md`
- **备餐建议只给商户 / 平台**：输出的是备餐量与补货建议，是运营动作，不是学生推荐
- **准时率 / 备餐依赖近 28–30 天订单**：库里历史订单较老时显示「暂无数据」；用 `scripts/demo-orders.sh` 可准备并还原
- 部分耗时优化点（如把支付 HTTP 调用移出事务）已在代码注释中标注，未实施

---

## 十、数据与安全

- 数据库脚本只包含虚构的演示数据，不含真实用户信息
- 支付密钥、数据库密码、DeepSeek key 一律通过 `.env` 注入，`.env` 从未进入版本库
- **密码不落日志**：`TUser.password` / `LoginRequest.password` 加了 `@ToString.Exclude`；注册/登录日志只记 `userId`；前端登录页不打印表单和 axios error 对象
- `jmeter/users.csv` 是合成账号名（`perf0001` … `perf0500`），不含真实用户
- 演示订单统一 `DEMO-` 前缀，`restore` 只删这一批，不碰真实订单
- 本仓库作者提交记录使用代码平台提供的匿名邮箱

---

## 十一、开发进度

- [x] 前后端脚手架、数据库设计（种子 10 张表 + 平台化迁移 4 张表 = **14 张**）
- [x] 后端业务接口（**18 个 Controller / 13 个 Service**）
- [x] 前端页面（Vue 3 + Naive UI，构建产物已打进后端 `static/`）
- [x] WebSocket 订单状态实时推送
- [x] RabbitMQ 延迟队列：超时未支付自动取消 + 库存回补
- [x] Docker 部署配置（compose 分档 + Nginx）
- [x] **秒杀模块**：Redis Lua + 一人一单 + MQ 异步下单 + 三处回补 + JMeter 对照
- [x] **支付宝沙箱支付**：整页收银台 + 通知/查询双轨 + 幂等 + 补单 + 超时关单
- [x] **秒杀链路一致性自查**：三判据定时对账，只报不修
- [x] **平台化一期**：评分快照、周榜轮换、投诉工单、信任卡、备餐建议
- [x] **测试与 CI**：25 个纯逻辑单测 + GitHub Actions + README 徽章
- [x] **演示可还原**：`prepare` / `restore` 脚本，准时率与备餐 p90 有数据可演示

> 前 6 项属于项目基线（原作者实现，我只做局部调整）；秒杀 / 支付 / 一致性 / 平台化一期 / 测试与 CI 是二次开发新增。平台化一期的详细验收记录见 `docs/platform-phase1-verified.md`。

---

## 说明

本项目基于开源校园点餐项目 [order_on_campus](https://gitee.com/zhangguohua0411/order_on_campus) 二次开发，**并非从零开发**；如原作者认为有不妥，请联系我，我会立即删除。设计与取舍见「三、关键设计」。

- Gitee：https://gitee.com/dyc11499/order_on_campus-master
- GitHub 镜像：https://github.com/dyc11125/order_on_campus-master
- CI：https://github.com/dyc11125/order_on_campus-master/actions/workflows/ci.yml