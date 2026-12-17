# 平台化第一阶段实施交接单（评分 / 榜单 / 投诉 / 备餐助手）

> 目标仓库：`D:\IDEA\order_on_campus-master\order_on_campus-master`
> 编写时间：2026-12-17　编写方：DuMate　执行方：VSCode + Claude
> 与既有文件的关系：`docs/platform-transformation-plan.md` 是完整设想（含入驻审核、资质审核流、黄牌红牌），**本文件只做其中能被验证的四件事**，其余在计划里保留为设计，不落地。
> 本文件是**待执行清单**。每完成一步，在该步末尾回填「执行结果」（大白话 + 实测数字）；原始命令 / SQL 输出记入 `docs/platform-phase1-verified.md`。

---

## 0. 工作协议

1. **先核实再动手**：每步开头有「现状锚点」，执行前用 `grep` / 读文件确认；不成立就停下报告。
2. **一步一提交**，commit message 见第 6 节；每步结束跑一次 `./mvnw -B test`（若该步补了测试）。
3. **不写没跑过的数字**：所有验收必须实际跑过，把命令输出或 SQL 结果贴进提交信息或 `docs/platform-phase1-verified.md`。
4. **本机约束**：可用内存约 5.7GB、WSL2 上限 4GB；后端用 `java -Xmx512m -jar` 跑，不要 IDE 调试 + 全栈容器同时开。
5. **第 8 节是要你现场确认的点**，未确认前不得按本文假设写代码。

---

## 1. 事实基线（2026-12-17 核实）

**现有表（10 张）**：`t_canteen`、`t_window`、`t_dish`、`t_cart`、`t_order`、`t_order_detail`、`t_evaluation`、`t_notification`、`t_seckill_activity`、`t_user`

**关键字段**
| 表 | 字段 | 现状 |
|---|---|---|
| `t_evaluation` | `order_id`（可空）、`window_id`、`rating`(1-5)、`content`、`reply`、`reply_time`、`create_time` | 无聚合字段 |
| `t_order` | `status`(0待支付/1待制作/2制作完成/3已取餐/4已取消)、`pickup_time`、`pickup_time_slot`(varchar，样例 `11:30-12:00`)、`window_id` | 无准时标记 |
| `t_window` | `id`、`canteen_id`、`admin_id`（唯一）、`status`、`sort_order` | 无评分字段 |
| `t_user` | `role`：`student` / `canteen_admin` / `system_admin` | — |

**关键类**
| 类 | 现状 | 本文用法 |
|---|---|---|
| `WindowController` | `GET /api/v1/windows/all` 直接返回 `List<TWindow>`，循环回填 `adminName` | 加两个 `@TableField(exist=false)` 字段并批量回填 |
| `TEvaluationMapper` | 只有 `BaseMapper<TEvaluation>`，无自定义聚合 | 新增聚合方法 |
| `TWindow` | 已用 `@TableField(exist=false) String adminName` 模式 | 照同一模式加 `score` / `ratingCount` |
| `TEvaluationServiceImpl.submitEvaluation` | **已强制** `status==3` 才可评；注释写明“支持同一订单多次评价” | 聚合时需按订单去重 |
| `TEvaluationServiceImpl.submitWindowReview` | **不校验订单**，可直接给档口打分 | 刷分口，聚合时排除 |
| `com.dyc.ooc.task` | 已有 `SeckillPreheatTask`、`SeckillReconcileTask`，`@EnableScheduling` 已开 | 新增任务照此包 |
| `StatsServiceImpl` | 已有 `wrapper.select("pickup_time_slot as slot, COUNT(*) as count")` 的聚合写法 | 备餐取数照此写法 |
| `GlobalExceptionHandler` | 已存在 `@RestControllerAdvice` | 不该再手写 try-catch 包返回 |
| 前端学生页 | `CanteenList.vue`、`MenuView.vue`、`MyOrders.vue`、`OrderDetail.vue`、`Cart.vue`、`PayResult.vue`、`Seckill.vue` | 评分/榜单展示入口 |

**表数量修正**：完整计划里写“新增三张表”，落地时是**四张**——评分快照、榜单快照、投诉工单，加一张资质表（字段见 5.1 DDL，5 个业务列）。理由是资质不放 `t_window`，避免动现有结构。

---

## 2. 第 0 步：开工前定三件事（0.5 天）

### 决策 1：排行榜采信哪些评价（必须定，否则分数没意义）

现状：`submitEvaluation` 有订单+状态校验；`submitWindowReview` 无订单也能评；且允许同一订单多条。

建议口径（写进代码注释，别只写文档）：
- **计入榜单**：`order_id IS NOT NULL` 的评价，且**同一订单只取最新一条**（`ROW_NUMBER() OVER (PARTITION BY order_id ORDER BY create_time DESC)`）。
- **不计入榜单**：`order_id IS NULL` 的窗口级评价，只用于详情页展示。

### 决策 2：是否支持“一名管理员管多个档口”

`t_window.admin_id`、`t_canteen.admin_id` 均为唯一索引。**本轮不动**，只记录：若后续要支持连锁承包商，需去唯一索引并改权限判断。

### 决策 3：迁移文件命名与幂等

新建 `docs/sql/migrate_platform_phase1.sql`，所有建表用 `CREATE TABLE IF NOT EXISTS`；执行前先查：
```sql
SELECT table_name FROM information_schema.tables
WHERE table_schema = 'order_on_campus'
  AND table_name IN ('t_merchant_score','t_ranking_snapshot','t_complaint','t_merchant_license');
```

### 第 0 步 执行结果（2026-12-17 15:47–15:49 实测）

- **决策 1/2/3 已落注释**：`docs/sql/migrate_platform_phase1.sql` 顶部三段决策 + `TEvaluationServiceImpl` 两个评价入口（一单多评按订单去重取最新、无订单评价不入榜）。
- **4 张表已建成**：表总数 10 → 14；`t_merchant_score` / `t_ranking_snapshot` / `t_complaint` / `t_merchant_license` 全部存在。
- **幂等已验证**：同一脚本连跑两次，第二次 `mysql_exit=0`、表总数不变（14）。
- **对原方案的一处修正**：`t_ranking_snapshot.scope_id` 由 `NULL` 改为 `NOT NULL DEFAULT 0`（global 固定 0）——唯一索引对 NULL 不去重，且 `DELETE ... WHERE scope_id=NULL` 匹配不到，原写法会让第 2 步幂等失效。
- **验收对照**：4 张表建成 ✅；口径写入代码注释 ✅；原始输出见 `docs/platform-phase1-verified.md` 第 0 步。
- **未提交**（按本机规则，等你说阶段完工）。

---

## 3. 第 1 步：把评价算成一个分（1 天）

### 3.1 DDL

```sql
CREATE TABLE IF NOT EXISTS t_merchant_score (
  id           bigint NOT NULL AUTO_INCREMENT,
  window_id    bigint NOT NULL,
  biz_date     date   NOT NULL,
  bayes_score  decimal(4,2) NOT NULL COMMENT '贝叶斯分 0-5',
  final_score  decimal(4,2) NOT NULL COMMENT '最终分 = 贝叶斯 + 准时率 + 惩罚',
  rating_count int NOT NULL COMMENT '计入的评价条数（按订单去重后）',
  ontime_rate  decimal(4,3) NULL COMMENT '近30天准时率 0-1，本步先留空',
  penalty      decimal(4,3) NOT NULL DEFAULT 0 COMMENT '惩罚系数 0-1',
  calc_time    datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_window_date (window_id, biz_date)
) COMMENT '商户评分快照';
```

### 3.2 Mapper（`TEvaluationMapper` 新增）

```java
@Select("""
SELECT COUNT(*) AS cnt, SUM(t.rating) AS raw_sum,
       SUM(CASE WHEN t.create_time >= DATE_SUB(NOW(), INTERVAL 90 DAY) THEN 1.0
                WHEN t.create_time >= DATE_SUB(NOW(), INTERVAL 180 DAY) THEN 0.5
                ELSE 0.2 END) AS w_sum,
       SUM(t.rating * CASE WHEN t.create_time >= DATE_SUB(NOW(), INTERVAL 90 DAY) THEN 1.0
                WHEN t.create_time >= DATE_SUB(NOW(), INTERVAL 180 DAY) THEN 0.5
                ELSE 0.2 END) AS w_rating_sum
FROM (
  SELECT e.*, ROW_NUMBER() OVER (PARTITION BY e.order_id ORDER BY e.create_time DESC) rn
  FROM t_evaluation e
  WHERE e.window_id = #{windowId} AND e.order_id IS NOT NULL
) t
WHERE t.rn = 1
""")
Map<String, Object> selectAggByWindow(@Param("windowId") Long windowId);
```
**注意**：返回用 `Map` 避免再建一个 DTO；若返回 `null` 字段，Java 侧按 0 处理。

### 3.3 任务（`com.dyc.ooc.task.ScoreRecalcTask` 新建）

```java
@Component
public class ScoreRecalcTask {
    // 每日 03:10 重算当天快照（避开 03:00 的周榜单任务）
    @Scheduled(cron = "0 10 3 * * ?")
    public void recalcDaily() { ... }
}
```
任务体：
1. 先算全站均分 `m`：对 `t_merchant_score` 当天已存在记录取平均；首日无数据时退回 `3.0`（写常量并注释“冷启动默认值”）。
2. 遍历所有 `t_window`（`status=1`），调 `selectAggByWindow`，算：
   `bayes = (20 * m + w_rating_sum) / (20 + w_sum)`；无评价时 `bayes = m`，`ratingCount=0`。
3. `final_score` 本步先等于 `bayes`（准时率与惩罚在第 3 步接入）。
4. `INSERT ... ON DUPLICATE KEY UPDATE` 按 `(window_id, biz_date)` upsert。

### 3.4 接口

- 新建 `ScoreController`：`GET /api/v1/windows/{id}/score`
  响应（`SaResult` 包装）：
  ```json
  {"score": 4.32, "bayesScore": 4.35, "ratingCount": 27, "trend": [{"date":"2026-12-11","score":4.28}]}
  ```
  `trend` 取近 30 天 `t_merchant_score`，无数据返回空数组（不是 null）。
- 改 `WindowController./all`：给 `TWindow` 加
  ```java
  @TableField(exist = false) private BigDecimal score;
  @TableField(exist = false) private Integer ratingCount;
  ```
  回填方式：**先一次性** `SELECT window_id, final_score, rating_count FROM t_merchant_score WHERE biz_date = 最新日期` 放进 `Map`，再循环赋值——**不要在循环里查库**。

### 3.5 前端

- `MenuView.vue`：档口头部显示 `score` + `ratingCount`（保留一位小数）。
- `CanteenList.vue`：列表项右侧显示分数徽标；无分数时不显示（不要显示 0.0）。

### 3.6 验收

```sql
-- ① 手算 vs 接口，误差 ≤ 0.01
SELECT window_id, ROUND((20*:m + SUM(rating*w))/(20+SUM(w)),2) AS expect
FROM (SELECT e.*, ROW_NUMBER() OVER (PARTITION BY order_id ORDER BY create_time DESC) rn,
             CASE WHEN create_time >= DATE_SUB(NOW(), INTERVAL 90 DAY) THEN 1.0
                  WHEN create_time >= DATE_SUB(NOW(), INTERVAL 180 DAY) THEN 0.5 ELSE 0.2 END w
      FROM t_evaluation e WHERE window_id = :wid AND order_id IS NOT NULL) t
WHERE rn = 1;
```
② 先验生效：造 A（1 条 5 星）、B（30 条 4 星），`A.final_score < B.final_score`。
③ 时间衰减：把一条评价 `create_time` 改到 120 天前，重跑任务，该档口分数下降。
④ 幂等：连跑两次，`SELECT COUNT(*) FROM t_merchant_score` 不变、值不变。
⑤ 去重生效：同一订单插两条评价（不同 rating），聚合只算最新一条（`rating_count` 加 1 而不是 2）。

**回滚点**：`DROP TABLE t_merchant_score;` + revert 该提交，不影响任何现有表。

### 第 1 步 执行结果（2026-12-17 15:56–16:04 实测）

- **实现完成**：`TEvaluationMapper.selectAggByWindow`（只算有订单的评价、按订单取最新、90/180 天权重）、`TMerchantScore` + Mapper（upsert / 先验均分 / 最新快照批量查）、`ScoreRecalcTask`（每日 03:10）、`ScoreController`（`GET /windows/{id}/score`）、`TWindow` 加 `score`/`ratingCount` 并在 `/windows/all` 批量回填、`MenuView.vue` 显示评分与条数。
- **验收 5 条全过**：①手算 3.10/3.11 = 接口 3.10/3.11；②单条 5 星 **3.10** < 30 条 4 星 **3.60**；③评价改到 120 天前，分数 **3.10 → 3.05**；④同日连跑两次，6 行快照逐字段完全一致；⑤同一订单两条评价 `rating_count=2`（不是 3）。
- **两处对方案的修正**：
  1. **先验 m 改为「今天之前最新一天的全站均分」**（首日 3.0）。原文取「当天已存在记录平均」，会让同日重跑把上次结果算进 m，所有无评价档口分数漂移，违反验收④。
  2. **前端展示位置改为 `MenuView.vue` 档口条/标题栏**。`CanteenList.vue` 列的是食堂不是档口，没有单档口分数可挂；原代码引用的 `avgRating` 后端从未返回，本次一并换成 `score`/`ratingCount`。
- **额外增加**：`POST /api/v1/windows/scores/recalc`（system_admin），用于运维手动重算与验收复跑；定时任务仍为每日 03:10。
- **前端**：`npm run build` 成功，静态产物已同步并重打 jar；`/assets/MenuView-DfjJaWid.js` 返回 200。**未做浏览器截图验证**。
- **验收对照**：档口页可显示分数（接口/产物层面）✅；5 条验收全过 ✅。原始输出见 `docs/platform-phase1-verified.md` 第 1 步。
- **未提交**（按本机规则，等你说阶段完工）。

---

## 4. 第 2 步：把分数变成榜（1 天）

### 4.1 DDL

```sql
CREATE TABLE IF NOT EXISTS t_ranking_snapshot (
  id          bigint NOT NULL AUTO_INCREMENT,
  period_key  varchar(10) NOT NULL COMMENT '如 2026-W51',
  scope       varchar(10) NOT NULL COMMENT 'global/canteen',
  scope_id    bigint NULL COMMENT '食堂ID，global 为空',
  window_id   bigint NOT NULL,
  rank_no     int NOT NULL COMMENT '1-10',
  score       decimal(4,2) NOT NULL,
  create_time datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_period_scope_window (period_key, scope, scope_id, window_id)
) COMMENT '榜单快照';
```

### 4.2 任务（`ScoreRecalcTask` 内新增方法）

```java
@Scheduled(cron = "0 0 3 ? * MON")   // 每周一 03:00
public void buildWeeklyRanking() { ... }
```
逻辑：
1. `period_key = "yyyy-'W'ww"`（ISO 周，`WeekFields.ISO`），**同一周内重复执行结果一致**。
2. 取当日 `t_merchant_score` 最新快照，按 `final_score` 降序取前 10。
3. `scope=global` 写一份；再按 `canteen_id` 分组，每个食堂写一份 `scope=canteen`。
4. **幂等**：先 `DELETE FROM t_ranking_snapshot WHERE period_key=? AND scope=? AND scope_id=?`，再批量插入。

### 4.3 轮换（后端做，不要前端各写一遍）

规则：`rank_no` 固定存 1–10（真实名次）；**展示顺序**另算：
```
前 3 名：原序不变
第 4–10 名：展示位置 = 4 + ((rank_no - 4 + weekIndex) % 7)
weekIndex = ISO 周序号
```
在接口层组装 `displayOrder` 字段，库里不改 `rank_no`——这样历史快照永远可复原。

### 4.4 接口

`RankingController`：`GET /api/v1/rankings?scope=global|canteen&canteenId=&periodKey=`
- `periodKey` 不传取本周；查不到则返回空数组（不报错，新一周首次查询前可能还没生成）。
- 响应每项：`{windowId, windowName, canteenName, rankNo, displayOrder, score}`。

### 4.5 验收
① 同一 `periodKey` 反复查询结果一致（快照，不实时算）。
② 手工插入两条分数相近的窗口，改系统时间或直接调用 `buildWeeklyRanking()` 换周，`displayOrder` 变化而 `rankNo` 不变。
③ `GET /rankings` 不触发聚合计算（查库即可，响应 < 100ms）。
④ 无榜单数据的食堂返回空数组，不 500。

**回滚点**：`DROP TABLE t_ranking_snapshot;` + 删除该任务方法。

### 第 2 步 执行结果（2026-12-17 16:06–16:12 实测）

- **实现完成**：`TRankingSnapshot` + Mapper（先删后插）、`ScoreRecalcTask` 周榜方法（每周一 03:00，global + 每个食堂各前 10）、`RankingController`（`GET /api/v1/rankings`）、`SaTokenConfig` 放行榜单 GET。
- **验收 4 条全过**：①同周期多次查询结果一致（快照，非实时聚合）；②W50/W51 的 `rankNo` 不变，第 4–6 名 `displayOrder` 分别 5/6/7 → 6/7/8；③5 次查询耗时 **9.8–12.3ms**（< 100ms），只查快照表；④不存在的食堂返回 **HTTP 200 + `[]`**。
- **幂等**：W50 连续重建两次均 12 行（global 6 + 3 个食堂 × 2）。
- **三处实现说明**：
  1. 周榜任务 03:00 早于每日 03:10 重算，**取「不晚于当天」的最近一个快照日（通常周日）**，不是当天；
  2. 增加 `POST /api/v1/rankings/rebuild?date=`（system_admin），用于运维补跑与验收换周；
  3. `GET /api/v1/rankings` 加入 SaToken 游客可读名单，否则前台榜单会被 401 挡住。
- **数据清理**：W50 合成分数与快照已删，保留本周 W51（global 6 + canteen 6）。
- **未提交**（按本机规则，等你说阶段完工）。

---

## 5. 第 3 步：投诉工单 + 信任卡（2 天）

### 5.1 DDL

```sql
CREATE TABLE IF NOT EXISTS t_complaint (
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
  KEY idx_window_status (window_id, status),
  KEY idx_user (user_id)
) COMMENT '投诉工单';

CREATE TABLE IF NOT EXISTS t_merchant_license (
  id          bigint NOT NULL AUTO_INCREMENT,
  window_id   bigint NOT NULL,
  license_no  varchar(80) NOT NULL COMMENT '食品经营许可证号',
  expire_date date NULL,
  verified    tinyint NOT NULL DEFAULT 0 COMMENT '0未核验 1已核验',
  PRIMARY KEY (id),
  KEY idx_window (window_id)
) COMMENT '商户资质（仅展示，不做审核流）';
```

### 5.2 接口与权限

| 接口 | 权限 | 说明 |
|---|---|---|
| `POST /api/v1/complaints` | student | 提交后写 `t_notification`（type=`system`）通知商户 |
| `GET /api/v1/complaints/my` | student | 我的投诉 |
| `GET /api/v1/complaints?status=&windowId=` | canteen_admin / system_admin | 列表；商户只能看本食堂 |
| `PUT /api/v1/complaints/{id}/handle` | 见下 | 处理 |
| `GET /api/v1/windows/{id}/trust` | 所有人 | 信任卡 |

**处理权限的硬规则**（写在方法体第一行，不要靠注解）：
```java
if ("food_safety".equals(c.getType()) && !"system_admin".equals(role)) {
    return SaResult.error("食品安全类投诉仅平台可判定");
}
```
理由：食安由商户自审，“放心点餐”就不成立。

> 配套申诉设计（本期只设计、不实现）：`docs/complaint-appeal-design.md`。

### 5.3 惩罚接入评分（只做一条，不做黄牌红牌）

在 `ScoreRecalcTask` 里：
```
penalty = min(1, 0.2 * 近30天投诉成立数 + 0.5 * 近30天食安投诉成立数)
final_score = 0.85 * bayes + 0.15 * (5 * (1 - penalty))
```
**阈值全部写在配置里**（如 `app.score.penalty-weight`），不要硬编码——将来调参不用改代码。

### 5.4 信任卡

`GET /api/v1/windows/{id}/trust` 返回四项：
```json
{"score":4.32,"ratingCount":27,"ontimeRate":0.93,"complaints30d":2,
 "avgHandleHours":6.5,"license":{"no":"JY...","expireDate":"2027-05-01","verified":true}}
```
**缺数据一律返回 `null`**，不要返回 0——"0 次投诉"和"没有投诉数据"是两件事。

### 5.5 准时率（先写测试再写实现）

`pickup_time_slot` 是 `varchar`，样例 `11:30-12:00`。写一个 `SlotParser`：
- 输入 `"11:30-12:00"` + `LocalDate`，输出结束时刻 `12:00`。
- **边界**：起止时间相同或格式非法 → 返回 `null`（该单不计入准时率），不要抛异常。
- 单测覆盖：正常、缺省、非法格式、跨零点（`22:00-01:00`，按 +1 天算）。

### 5.6 验收
① 学生提交投诉后，商户端列表可见；`canteen_admin` 处理 `food_safety` 返回 403。
② 处理为“成立”后重算，`final_score` 下降，且能量化降幅。
③ `SlotParser` 单测 4 个用例全过。
④ 信任卡缺数据返回 `null`，前端显示“暂无数据”。

**回滚点**：`DROP TABLE t_complaint, t_merchant_license;`；把 `penalty` 恒置 0 即可退回旧分。

### 第 3 步 执行结果（2026-12-17 16:15–16:27 实测）

- **实现完成**：`TComplaint`/Mapper、`TMerchantLicense`/Mapper、`SlotParser`、`ComplaintController`（提交 / 我的 / 商户列表 / 处理）、`TrustController`（信任卡）、`ScoreRecalcTask` 接入准时率与惩罚、`app.score.*` 配置、前端档口页「信任卡」弹层。
- **验收 4 条全过**：
  1. 学生提交 2 条投诉，商户列表可见；`canteen_admin` 处理 food_safety 返回 **HTTP 200 + 业务码 403**（项目统一返回风格，前端按 `res.code` 判断）、处理 quality 返回 200；平台处理食安 200；提交时写 2 条 system 通知。
  2. 两条投诉均成立后重算：窗口 1 的 final **3.39 → 2.71**（penalty=0.9，可量化降幅 -0.68）。
  3. `SlotParser` 单测 **5/5 通过**（正常 / 缺省 / 非法 / 跨零点 / 起止相同）。
  4. 信任卡缺数据：窗口 4 只返回 score/ratingCount，其余字段缺失；前端统一显示「暂无数据」，产物已构建并验证。
- **准时率**：库内订单全部超出 30 天 → `ontime_rate=null`；临时把订单 1 改到今天验证 `1.000`，已还原。
- **两处说明**：
  1. 惩罚公式里食安投诉同时计入「成立数」和「食安数」，2 条成立含 1 条食安 = **0.9**（不是 0.7）；
  2. 全局 Jackson `non_null` 会让 null 字段表现为「字段缺失」而不是字面 `null`，前端按缺失处理即可。
- **数据清理**：测试投诉/学生/通知已删，重算恢复无惩罚分，W51 周榜已重建（12 行）。
- **未提交**（按本机规则，等你说阶段完工）。

---

## 6. 第 4 步：备餐建议助手（1.5 天）

### 6.1 取数（照 `StatsServiceImpl` 现有写法）

按 `(DATE(o.create_time), o.window_id, o.pickup_time_slot)` 汇总最近 28 天 `t_order_detail.quantity`，只统计 `o.status IN (2,3)`。

```sql
SELECT DATE(o.create_time) biz_date, o.pickup_time_slot slot, SUM(od.quantity) qty
FROM t_order o JOIN t_order_detail od ON od.order_id = o.id
WHERE o.window_id = #{windowId} AND o.status IN (2,3)
  AND o.create_time >= DATE_SUB(CURDATE(), INTERVAL 28 DAY)
GROUP BY biz_date, o.pickup_time_slot;
```

### 6.2 计算与降级

- Java 排序取 `p50`/`p90`；`samples < 8` 只返回样本数并置 `degraded=false, advice=null`。
- 调模型用 `RestClient`（Boot 3.5 自带，不加依赖），配置项 `app.llm.api-key` / `app.llm.base-url` / `app.llm.model`。
- **失败即降级**：超时或非 200 → 返回数值 + `degraded=true`，不抛 500，不重试超过 1 次。

### 6.3 接口

`GET /api/v1/prep/suggestion?windowId=&date=`
```json
{"suggestQty": 182, "p50": 170, "p90": 182, "samples": 20, "advice": "建议备 182 份…", "degraded": false}
```

### 6.4 验收
① 有 30 天数据时返回建议量，且 `suggestQty == p90`。
② `samples < 8` 时 `advice=null`、返回样本数。
③ 把 key 改错或断网，接口仍 200 且 `degraded=true`。
④ 单次响应 < 2s（本地聚合 + 一次模型调用）。

> **与 `handoff-implementation-steps.md` T3 的合并口径（2026-12-17）**：备餐助手只按本节实现，T3 不再单独做。`samples < 8` 返回 `advice=null` 且 **`degraded=false`**（数据不足≠降级）；模型超时 / 断网 / 非 200 → 仍 200、`degraded=true`；单次 < 2s。

**为什么不做成 Agent**：这是固定三步（取数→算分位→给建议），没有分支，做成 Agent 只会引入 planner 与多轮状态，收益为零。

### 第 4 步 执行结果（2026-12-17 16:30–16:40 实测）

- **实现完成**：`TOrderMapper.selectDailyPrepQuantities`（近 28 天 status 2/3 按日汇总）、`PrepSuggestionServiceImpl`（p50/p90、`samples<8` 不给建议、RestClient 调 DeepSeek、失败降级）、`PrepController`（`GET /api/v1/prep/suggestion`）、`app.llm.*` 配置；key 复用 ai-qa，写在 `.env`（gitignored），`.env.example` 只放占位符。
- **验收 4 条全过**：
  1. 8 天样本 `[2,4,2,2,2,2,3,2]` → p50=2、p90=4、**suggestQty=4**，模型给出可执行建议，`degraded=false`；
  2. 3 个样本 → 只返回 `samples=3`、`degraded=false`，不给建议；
  3. 错误 key（8097 临时实例）→ **HTTP 200**、数值齐全、`degraded=true`、无 advice；
  4. 响应耗时：正常 **0.764s**、降级 **0.401s**，均 < 2s。
- **口径修正**：方案 6.1 按「日期 + 时段」分组，但接口无时段参数、建议是全天备餐量，按时段分组会混样本；实现改为**按业务日汇总**（跨时段求和），取 `date` 之前 28 天（不含当日）。
- **降级语义（与 T3 合并口径一致）**：`samples<8` → `advice=null`、`degraded=false`（数据不足不是降级）；模型超时/非 200/解析失败/空内容 → 200、`degraded=true`、`advice` 缺失，不重试。
- **测试数据已还原**：临时挪动的订单 `window_id`/`create_time` 已逐行恢复，临时表已删；重算后准时率/分数回到原值。
- **未提交**（按本机规则，等你说阶段完工）。

---

## 7. 提交节奏与依赖

| 步 | 依赖 | 估时 | commit message | 完成标志 |
|---|---|---|---|---|
| 0 | — | 0.5 天 | `chore(db): 平台化一期迁移脚本与口径注释` | 4 张表建成、口径写入注释 |
| 1 | 0 | 1 天 | `feat(score): 贝叶斯评分快照与档口评分卡` | 档口页出现分数，5 条验收全过 |
| 2 | 1 | 1 天 | `feat(ranking): 周快照榜单与前 3 固定轮换` | 榜单可查、轮换可复现 |
| 3 | 1 | 2 天 | `feat(complaint): 工单、食安平台判定与信任卡` | 投诉闭环、信任卡四项齐全 |
| 4 | 0（不依赖 1–3） | 1.5 天 | `feat(prep): 备餐建议（降级可用）` | 一句问话出一个数、断网可降级 |

**顺序理由**：评分是地基；榜单读评分；信任卡同时读评分与投诉；备餐助手不依赖前三件，但它是唯一接外部模型的，不确定性最大，放最后以免拖住主线。

---

## 8. 六个容易踩的坑

1. **窗口列表直接返回实体**：新增字段必须 `@TableField(exist = false)`，否则 MyBatis-Plus 会当列查询，报 `Unknown column`。
2. **N+1 查询**：`/windows/all` 里不要逐条查评分，先批量查成 `Map` 再赋值。
3. **一单多评**：代码注释明确支持，聚合不去重会被人一单刷十条。
4. **无订单评价**：`submitWindowReview` 不校验订单，必须排除在榜单之外。
5. **时段解析**：`pickup_time_slot` 是字符串，跨零点与非法格式都要兜住，宁可返回 `null` 计入"不计"，不要抛异常污染统计。
6. **任务重复插入**：快照表必须有唯一键 + `ON DUPLICATE KEY UPDATE` / 先删后插，否则每跑一次多一批重复行。

---

## 9. 需现场核实（未确认前不要按本文假设写代码）

1. `t_merchant_score` 等在 `order_on_campus` 库中是否已存在（先跑第 0 步的 `information_schema` 查询）。
2. 现有数据里 `t_evaluation.order_id IS NULL` 的条数占比——如果占比很高，说明"无订单评价"是主要用法，决策 1 需要重新定。
3. `MenuView.vue` 取档口详情当前调用哪个接口，是否已经返回窗口对象（决定是后端加字段还是前端另调 `/score`）。
4. `pickup_time_slot` 是否存在非 `HH:mm-HH:mm` 的脏数据（跑 `SELECT DISTINCT pickup_time_slot` 看一遍）。
5. `GlobalExceptionHandler` 对 `RuntimeException` 的处理格式，避免新接口抛错时返回体与现有不一致。
6. `SeckillReconcileTask` 是否有防并发执行的手段（Redis 锁或单机串行）；`ScoreRecalcTask` 是否需要同样的保护——多实例部署时必须加，本机单实例可先不加但要注明。