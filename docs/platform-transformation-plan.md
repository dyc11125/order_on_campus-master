# 校园点餐平台化改造方案与实施步骤（对标“词元所”）

> 目标仓库：`D:\IDEA\order_on_campus-master\order_on_campus-master`
> 编写时间：2026-12-17　编写方：DuMate　执行方：VSCode + Claude
> 定位：本项目仍作为**后端项目**使用（与 ai-qa-system 的 RAG 项目区分），本方案不引入向量检索、不做推荐算法，重点是把"单食堂点餐系统"改成"平台统一管理多商户"。
> 本文件是**待执行清单**，不是已完成记录。

---

## 0. 工作协议

1. **先核实再动手**：每阶段开头列了「现状锚点」，执行前用 `grep` / 读文件确认；锚点不成立就停下报告，不要硬改。
2. **一阶段一提交**，commit message 见第 10 节。
3. **不写没跑过的数字**：评分、准时率、榜单名次都要能在库里用 SQL 复现；跑不出来就写"未验证"。
4. **本机约束**：可用内存 5.7GB、WSL2 上限 4GB。评分重算只用 MySQL 聚合 + 现有 `@Scheduled`，不要引 Elasticsearch、不要引消息中间件新实例。
5. **第 13 节是必须由你现场确认的点**，未确认前不得按本文假设直接写代码。

---

## 1. 理念对齐：词元所是什么，以及怎么映射到校园点餐

**核实结果（2026-12-17 检索）**：百度在 **2026 世界大会（11 月 12 日）** 发布大模型交易平台 **“词元所”**，定位是"大模型的交易所"——汇聚模型与模型提供商，让企业及个人能便捷地找到、购买、使用**可信**的模型 Token。李彦宏给出的问题原话是："同一款模型，有的贵有的便宜，来源五花八门，质量参差不齐。选来选去，就是不放心、不敢用。"并指出中转站"并不对模型效果和服务稳定性负责"。（来源：百度世界 2026 相关报道与人民日报报道页；**属二手转述，未见官方产品文档**）

**可迁移的三条底层逻辑**（这是本方案的理论依据）：

| 词元所的逻辑 | 校园平台的对应物 |
|---|---|
| 汇聚分散的供给方（模型提供商），平台统一入口 | 汇聚食堂/档口（商户），平台统一入口 |
| 供给侧质量参差 → 用户"不放心、不敢用" | 档口质量参差 → 学生"不敢点、怕踩坑" |
| 平台对效果与稳定性负责（区别于只做中转） | 平台对食安与履约负责（资质、抽检、投诉闭环） |
| 可比：同一模型的价格/质量可横向对比 | 可比：同品类档口的价格/份量/评分/出餐时长可横向对比 |

**明确不照搬的部分**（避免为了贴概念而做错事）：
- **不做 Token 式计量与按调用计费**。模型按 token 计费是因为算力消耗可计量；餐饮的计量单位是"份"，硬套 token 只会增加无意义复杂度。
- **不做"模型上下架"式的纯货架**。餐饮有履约（出餐、取餐、食安），货架模式不解决"敢不敢吃"。
- **不做撮合竞价/拍卖**。校园场景价格敏感且受监管，竞价会直接伤害学生利益。

**一句话定位**：词元所解决的是"模型不敢用"，本平台解决的是"饭不敢点"——两者都是**用平台的信用体系给分散供给方背书**。

---

## 2. 现状盘点（已核实，可作为施工依据）

**已有的表（`docs/sql/order_on_campus.sql`）**

| 表 | 关键字段 | 说明 |
|---|---|---|
| `t_canteen` | `id`、`name`、`status`(1营业/0歇业)、`admin_id`（**唯一索引**） | 食堂 |
| `t_window` | `id`、`canteen_id`、`name`、`status`、`admin_id`（**唯一索引**） | 档口/窗口 |
| `t_evaluation` | `order_id`(可空)、`user_id`、`window_id`、`rating`(1-5)、`content`、`reply`、`reply_time` | 评价 |
| `t_order` | `window_id`、`status`(0待支付/1待制作/2制作完成/3已取餐/4已取消)、`pickup_time_slot`、`total_amount` | 订单 |
| `t_user` | `role`：`student` / `canteen_admin` / `system_admin` | 三档角色已存在 |
| `t_notification` | `type`：`order_status` / `pickup_remind` / `system` | 站内通知 |

**已有的接口（`/api/v1` 前缀）**
- `EvaluationController`：`POST /api/v1/evaluations`、`GET /my-orders`、`GET /order/{orderId}`、`GET`（列表）、`POST /{id}/reply`、`GET /my`
- `WindowController`：`GET /my`、`POST`、`GET /all`、`PUT /{id}/assign-admin`、`PUT /{id}`、`DELETE /{id}`

**已具备的工程能力**：`@EnableScheduling` 已开启，`com.dyc.ooc.task` 下已有 `SeckillPreheatTask`、`SeckillReconcileTask` 两个定时任务——评分重算可以照这个模式加，不需要新框架。

**缺口（本方案要补的）**
1. 没有**入驻申请与审核**状态机：现在建食堂/窗口就是直接插表。
2. 没有**资质与食安凭证**：学生无从判断"敢不敢吃"。
3. 只有评价明细，没有**聚合评分、没有榜单、没有防刷**。
4. 没有**竞争规则**：曝光位、降权、黄牌红牌、清退都没有。
5. 没有**投诉工单**：`t_notification` 只能发通知，不能闭环处理。
6. 没有**商户退出**路径。

---

## 3. 目标形态

三层结构，**平台 → 食堂（经营主体）→ 档口（商户）→ 学生**：

- **平台（system_admin）**：审核入驻、审资质、定榜单规则、处理投诉与申诉、执行清退。平台是唯一对"食安与履约"负责的角色——这是与"中转站"的根本区别。
- **食堂/承包商（canteen_admin）**：作为经营主体入驻，管理下属档口。
- **档口（window，商户）**：学生实际点餐的对象，有独立的评分、榜单名次、资质与惩戒记录。
- **学生（student）**：点餐、评价（仅限已完成订单）、投诉、查看信任卡。

> 为什么是三层而不是两层：现有表已经是 `t_canteen` + `t_window` 两层，改造成两层会动大量数据与接口；词元所也是"平台-供应商"两层，但校园里食堂是天然的资质持有方，保留三层更贴合现实，且改造量最小。

---

## 4. 角色与权限矩阵

| 能力 | student | canteen_admin | system_admin |
|---|---|---|---|
| 浏览档口/榜单/信任卡 | ✅ | ✅ | ✅ |
| 下单、支付、取餐 | ✅ | — | — |
| 提交评价 | ✅（仅 `t_order.status=3`） | — | — |
| 回复评价 | — | ✅（本食堂） | — |
| 提交投诉 | ✅ | — | — |
| 处理投诉（首次判定） | — | ✅（本食堂，仅 quality/timeout/service） | ✅ |
| 食安类投诉判定 | — | — | ✅（仅平台） |
| 提交入驻申请 | — | ✅ | — |
| 审核入驻/资质 | — | — | ✅ |
| 配置榜单权重 | — | — | ✅ |
| 查看本食堂榜单与评分卡 | — | ✅ | ✅ |
| 黄牌预警/红牌下架 | 只读可见 | 收到通知 | ✅ 执行 |

**食安类投诉必须由平台判定**，不允许商户自审——这是"放心点餐"能不能成立的关键设计，不是流程洁癖。

---

## 5. 入驻与退出流程

**入驻状态机**（`t_merchant_application.status`）：
`0 草稿 → 1 待审核 → 2 通过（上线）`；`1 → 3 驳回（可改后重提）`；`2 → 4 已退出/清退`

```
商户提交申请（名称、所属食堂、联系人、营业执照号）
   ↓
平台审核（2 个工作日内；超时自动提醒，不自动通过）
   ↓ 通过
创建/绑定 t_window（status=1），t_merchant_application.window_id 回填
   ↓
上传资质（食品经营许可证、健康证、留样记录）→ 平台逐项审核
   ↓
进入榜单（新店保护期 90 天，见第 6 节）
```

**退出路径（三条，必须都实现）**
1. **主动退出**：商户申请 → 平台确认 → 结清在途订单（`status in (0,1,2)` 必须走完或退款）→ `window.status=0` → `application.status=4`。
2. **到期未续**：资质过期超过 15 天未更新 → 自动下架并通知。
3. **清退**：红牌累计 3 次，或食安投诉成立 → 平台执行清退，保留 30 天申诉窗口。

---

## 6. 评分与排名规则

**6.1 评分公式（可解释、可复现）**

对每个档口，按以下三项加权：

```
bayes = (C * m + Σ(ri * wi)) / (C + Σwi)
  C  = 20        // 先验评价数（防止 3 条 5 星冲榜）
  m  = 平台当月全站档口平均分
  ri = 单条评分（1-5）
  wi = 时间衰减权重：≤90 天 = 1.0；91–180 天 = 0.5；>180 天 = 0.2

ontime = 近 30 天 status=3 的订单中，pickup_time ≤ 该时段结束时间的比例
         若该档口近 30 天无完成订单 → 取平台均值（不记 0 分）

penalty = min(1, 0.2 × 近30天投诉成立数 + 0.5 × 近30天食安投诉成立数)

final_score = 0.6 × bayes + 0.25 × (5 × ontime) + 0.15 × (5 × (1 − penalty))
```

**为什么用贝叶斯平均而不是直接平均**：直接平均会让"1 条 5 星"排到"200 条 4.8 星"前面，这正是"不敢用"的来源之一。C=20 是经验值，写在配置里可调。

**6.2 防刷（榜单上线的前置条件，不是可选项）**

1. **只有已取餐订单可评**：`t_order.status=3` 且 `t_order.user_id = 当前用户`。现有 `submitWindowReview(userId, windowId, rating, content)` 允许**无订单直接评价档口**，这是刷分入口，必须关闭或仅限 `canteen_admin` 内部测试账号。
2. **一单一评**：`t_evaluation.order_id` 上加唯一索引（注意：`migrate_multi_eval.sql` 曾主动删掉了这个唯一索引，见第 13 节）。
3. **同用户同档口每日上限 1 条**（若坚持保留"无订单评价"，则用这条兜底）。
4. **异常检测（轻量）**：同一 `user_id` 在 10 分钟内对 ≥5 个档口打分 → 标记为可疑，不纳入聚合（写 `t_evaluation.suspicious=1`）。

**6.3 榜单规则**

- 榜单类型：**全校总榜**（MVP 必做）、**食堂内榜**（MVP 必做）、品类榜（不做，见第 12 节）。
- 重算频率：每周一 03:00（`ScoreRecalcTask`），另提供手动接口幂等重算。
- 展示位：第 1–3 名固定；**第 4–10 名按周轮换展示位**（避免"前 3 永远前 3"的马太效应，这是"良性竞争"的具体兑现方式）。
- 新店保护期：入驻 90 天内单列"新店"标签，参与榜单但不占轮换位，避免冷启动直接垫底。

---

## 7. 惩戒与良性竞争

| 级别 | 触发条件 | 后果 |
|---|---|---|
| 提醒 | 评分连续 2 周下滑 | 站内通知（复用 `t_notification`，type=`system`） |
| 黄牌 | 连续 2 周 `final_score < 3.5`，或近 7 天投诉成立 ≥3 | 榜单降权 20%、页面展示黄牌标识 |
| 红牌 | 连续 4 周黄牌，或食安类投诉成立 ≥1 | `t_window.status=0` 下架 7 天整改，整改后申诉恢复 |
| 清退 | 红牌累计 3 次，或资质过期 15 天未续 | 退出平台，30 天申诉期 |

**良性竞争的三个必要条件**（缺一个就会变成恶性竞争）：
1. **可比较**：价格、份量、出餐时长、评分同屏展示（第 9 节信任卡接口）。
2. **可申诉**：所有惩罚可申诉，申诉由平台复核，商户能看到依据（哪条投诉、哪笔订单）。
3. **有轮换**：曝光位不固化，否则新商户永远没有机会。

---

## 8. 数据模型变更

**8.1 新增表（DDL 草案，字段名以实际落地为准）**

```sql
-- 入驻申请
CREATE TABLE t_merchant_application (
  id            bigint NOT NULL AUTO_INCREMENT,
  applicant_id  bigint NOT NULL COMMENT '申请人 user_id',
  canteen_id    bigint NULL COMMENT '拟入驻食堂',
  window_id     bigint NULL COMMENT '通过后绑定的档口',
  merchant_name varchar(100) NOT NULL COMMENT '商户名称',
  contact_name  varchar(50)  NOT NULL,
  contact_phone varchar(20)  NOT NULL,
  license_no    varchar(50)  NOT NULL COMMENT '营业执照号',
  status        tinyint NOT NULL DEFAULT 0 COMMENT '0草稿 1待审 2通过 3驳回 4退出',
  reject_reason varchar(200) NULL,
  auditor_id    bigint NULL,
  audit_time    datetime NULL,
  create_time   datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_status (status),
  KEY idx_applicant (applicant_id)
) COMMENT '商户入驻申请';

-- 资质
CREATE TABLE t_merchant_license (
  id          bigint NOT NULL AUTO_INCREMENT,
  window_id   bigint NOT NULL,
  type        varchar(20) NOT NULL COMMENT 'business_license/food_permit/health_cert',
  license_no  varchar(80) NOT NULL,
  expire_date date NULL,
  file_url    varchar(500) NULL,
  status      tinyint NOT NULL DEFAULT 0 COMMENT '0待审 1通过 2驳回 3过期',
  auditor_id  bigint NULL,
  audit_time  datetime NULL,
  PRIMARY KEY (id),
  KEY idx_window (window_id),
  KEY idx_expire (expire_date)
) COMMENT '商户资质';

-- 评分快照（日粒度，供榜单与趋势图）
CREATE TABLE t_merchant_score (
  id            bigint NOT NULL AUTO_INCREMENT,
  window_id     bigint NOT NULL,
  biz_date      date NOT NULL,
  bayes_score   decimal(4,2) NOT NULL,
  final_score   decimal(4,2) NOT NULL,
  rating_count  int NOT NULL,
  ontime_rate   decimal(4,3) NULL,
  penalty       decimal(4,3) NOT NULL DEFAULT 0,
  calc_time     datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_window_date (window_id, biz_date)
) COMMENT '商户评分快照';

-- 榜单快照
CREATE TABLE t_ranking_snapshot (
  id          bigint NOT NULL AUTO_INCREMENT,
  period_type varchar(10) NOT NULL COMMENT 'weekly',
  period_key  varchar(10) NOT NULL COMMENT '如 2026-W51',
  scope       varchar(20) NOT NULL COMMENT 'global/canteen',
  scope_id    bigint NULL COMMENT '食堂ID，global 时为空',
  window_id   bigint NOT NULL,
  rank_no     int NOT NULL,
  score       decimal(4,2) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_period (period_type, period_key, scope, scope_id)
) COMMENT '榜单快照';

-- 投诉工单
CREATE TABLE t_complaint (
  id            bigint NOT NULL AUTO_INCREMENT,
  order_id      bigint NULL,
  user_id       bigint NOT NULL,
  window_id     bigint NOT NULL,
  type          varchar(20) NOT NULL COMMENT 'food_safety/quality/timeout/service',
  content       varchar(500) NOT NULL,
  images        varchar(1000) NULL,
  status        tinyint NOT NULL DEFAULT 0 COMMENT '0待处理 1处理中 2成立 3不成立 4已关闭',
  handler_id    bigint NULL,
  handle_result varchar(500) NULL,
  handle_time   datetime NULL,
  create_time   datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_window_status (window_id, status)
) COMMENT '投诉工单';
```

**8.2 现有表改动（尽量小）**
- `t_window`：`ADD COLUMN audit_status tinyint DEFAULT 2`（0待审/1通过/2无需审核），以及 `ADD COLUMN merchant_application_id bigint NULL`。
- `t_evaluation`：`ADD COLUMN suspicious tinyint DEFAULT 0`；`ADD UNIQUE INDEX uk_order (order_id)`（需先清理历史重复，见第 13 节）。
- `t_order`：不改结构；准时率用现有 `pickup_time` 与 `pickup_time_slot` 计算。

---

## 9. 接口清单

**复用（不改）**：`/api/v1/evaluations/*`、`/api/v1/windows/*`、`/api/v1/orders/*`

**新增**

| 方法与路径 | 用途 | 权限 |
|---|---|---|
| `POST /api/v1/merchant/applications` | 提交入驻申请 | canteen_admin |
| `GET /api/v1/merchant/applications/my` | 我的申请列表 | canteen_admin |
| `GET /api/v1/merchant/applications?status=` | 待审列表 | system_admin |
| `PUT /api/v1/merchant/applications/{id}/audit` | 审核通过/驳回 | system_admin |
| `POST /api/v1/merchant/applications/{id}/withdraw` | 主动退出 | canteen_admin |
| `POST /api/v1/windows/{id}/licenses` | 上传资质 | canteen_admin |
| `GET /api/v1/windows/{id}/licenses` | 查询资质（学生端脱敏：只返回类型+是否有效） | 所有人 |
| `PUT /api/v1/licenses/{id}/audit` | 资质审核 | system_admin |
| `GET /api/v1/rankings?scope=global|canteen&canteenId=&period=weekly` | 榜单 | 所有人 |
| `GET /api/v1/windows/{id}/score` | 商户评分卡（分项 + 近 30 天趋势） | 所有人 |
| `GET /api/v1/windows/{id}/trust` | 信任卡（评分/准时率/投诉响应/资质状态） | 所有人 |
| `POST /api/v1/complaints` | 提交投诉 | student |
| `GET /api/v1/complaints/my` | 我的投诉 | student |
| `GET /api/v1/complaints?status=&windowId=` | 工单列表 | canteen_admin / system_admin |
| `PUT /api/v1/complaints/{id}/handle` | 处理（食安类仅平台） | 按角色 |
| `POST /api/v1/admin/scores/recalc?periodKey=` | 手动重算（幂等） | system_admin |

响应统一用现有 `SaResult` 包装，不要新造返回结构。

---

## 10. 分阶段里程碑与验收

### M1｜数据模型 + 入驻审核（3 天）
**改动**：新增 5 张表、2 个字段；新增 `MerchantApplicationController`、`LicenseController`；`WindowController` 加"创建时绑定申请"。
**验收（逐条可核对）**
1. `POST /merchant/applications` 提交后 `status=1`，库里有记录。
2. `PUT /{id}/audit` 通过后：`t_window` 新增一行且 `status=1`，`application.window_id` 非空。
3. 驳回后 `status=3` 且 `reject_reason` 非空；重新提交生成**新**记录（不覆盖历史）。
4. 非 `system_admin` 调审核接口返回 403。
5. 资质过期日已过的记录，查询接口返回 `status=3`。

### M2｜评分聚合 + 榜单（3 天）
**改动**：新增 `t_merchant_score`、`t_ranking_snapshot`；新增 `com.dyc.ooc.task.ScoreRecalcTask`（照 `SeckillPreheatTask` 写法）；新增 `RankingController`、`ScoreController`。
**验收**
1. 用 SQL 手工算某个档口的 `bayes`，与接口返回一致（误差 ≤0.01）。
2. 造 3 条 5 星 vs 30 条 4 星两个档口，后者排名靠前（验证先验生效）。
3. 同一档口 91–180 天前的评价权重为 0.5（改动一条老评价日期，分数应变化）。
4. 榜单按 `period_key` 可查历史周快照，不随实时数据变动。
5. 手动重算接口连调两次，结果幂等。

### M3｜防刷 + 惩戒（2 天）
**改动**：评价入口收紧（仅 `status=3` 订单）、`t_evaluation` 唯一索引、黄牌/红牌判定并入 `ScoreRecalcTask`。
**验收**
1. 用未完成订单调评价接口 → 拒绝，且返回明确原因。
2. 同一订单重复评价 → 第二次被唯一索引拦截并返回友好提示。
3. 构造 `final_score<3.5` 连续 2 周数据 → 跑重算后该档口被标黄牌，且 `t_notification` 有一条 `system` 通知。
4. 食安投诉成立后，`t_window.status` 变为 0，且榜单不再展示该档口。

### M4｜投诉工单 + 信任卡（3 天）
**改动**：新增 `t_complaint`、`ComplaintController`、`TrustController`。
**验收**
1. 学生提交投诉后，商户端能在工单列表看到（按 `windowId` 过滤）。
2. 食安类投诉，`canteen_admin` 调处理接口返回 403，`system_admin` 可处理。
3. 处理为"成立"后，`penalty` 在下一次重算中生效（对比重算前后的 `final_score`）。
4. 信任卡接口返回：评分、准时率、近 30 天投诉数与响应时长、资质状态四项，缺数据时返回 `null` 而不是 0（避免误导）。

### M5｜运营后台（可选，2 天）
只做三件事：待审列表、榜单配置（权重可调）、清退与申诉。**不做**通用 CMS。

---

## 11. 本机约束与运行方式

- 后端必须用 `Order_On_Campus_backend/mvnw`（系统 Maven 3.6.1 不满足 Boot 3.5.15）。
- 容器只起 `mysql/redis/rabbitmq`（`docker compose --profile core up -d`，若已按交接单加上 profiles）；后端用 `java -Xms256m -Xmx512m -jar target/*.jar --spring.profiles.active=local` 在宿主跑。
- 评分重算是一次性聚合任务，几十个档口的量级下 MySQL 单机足够；**不要**引入 ES、不要做实时流式计算。
- 每阶段完成跑一次 `./mvnw -B test`（M1 起同步补测试，见交接单 T4）。

---

## 12. 不做清单

| 不做 | 理由 |
|---|---|
| 品类榜、个性化推荐 | 数据量小，推荐无意义；先把总榜做准 |
| Token 式计量 / 按调用计费 | 概念误用，与餐饮场景不匹配 |
| 竞价排名（谁出钱谁靠前） | 直接伤害"放心点餐"，且校园场景不可接受 |
| 实时大屏 / WebSocket 榜单推送 | 每周更新的榜单不需要实时通道 |
| 区块链存证 | 成本远大于收益，资质表 + 审核记录已够 |
| 自建消息推送 | 复用 `t_notification` 即可 |

---

## 13. 需现场核实（未确认前不得按本文假设写代码）

1. **评价唯一约束现状**：`docs/sql/migrate_multi_eval.sql` 里执行过 `ALTER TABLE t_evaluation DROP INDEX order_id;`（目的是支持一单多评）。本方案要求恢复"一单一评"，**必须先查清当初为什么要支持多评**，再决定是恢复唯一索引还是用"同单同档口只能一条"的折中。
2. **`t_window.admin_id` 与 `t_canteen.admin_id` 都是唯一索引**，意味着一个管理员只能管一个档口/食堂。若要支持"一个承包商管多个档口"，必须去掉唯一索引并改权限判断；这是**产品决策**，需你确认后再动。
3. **`submitWindowReview` 允许无订单评价**（`TEvaluationServiceImpl:173`），这是刷分入口。是否允许保留（如"扫码评价"），直接决定防刷策略，需确认。
4. **`t_order.status` 的时段口径**：准时率要用 `pickup_time` 与该时段结束时间比较，但 `pickup_time_slot` 是字符串（如"11:30-12:00"），解析规则需先确认。
5. **历史评价数据质量**：加唯一索引前要统计 `order_id` 重复量与空值量，重复数据需先清理。
6. **"词元所"的口径**：本文引用的定位与李彦宏原话来自媒体报道（人民日报报道页、多家转载），**未见百度官方产品文档**；若面试时要引用，建议只讲"平台给分散供给方背书"这一层，不要复述具体运营数字（如入驻 100 家、日均 7000 亿 token 等二手数据）。
7. **前端现状**：现有前端是否有商户端页面（食堂/窗口管理）未核实，M5 的运营后台工作量取决于此。