# 平台化一期验证记录

> **演示入口**：命令、前端链接与 prepare → 验收 → restore 全流程见 `docs/demo-walkthrough.md`。
> 开演前 `bash scripts/demo-orders.sh prepare`；演完 `bash scripts/demo-orders.sh restore`。

> 用途：`docs/platform-phase1-handoff.md` 各步「实际跑过的命令 / SQL 输出 / 时间戳」留档。
> 规则：只贴跑过的结果，测不出写「未测」；每节编号与交接单一致；交接单里只写结论，原始证据放这里。
> 开始时间：2026-12-17

## 口径决议（2026-12-17）

- **备餐助手以平台版为准，`handoff-implementation-steps.md` 的 T3 合并进本文第 4 步**：
  - `samples < 8`：返回样本数、`advice=null`、**`degraded=false`**（数据不足不是降级）；
  - 模型超时 / 断网 / 非 200：HTTP **200**、**`degraded=true`**；
  - 建议量 `suggestQty == p90`；单次响应 **< 2s**。
- 排行榜采信（决策 1）：`order_id IS NOT NULL` 的评价，且同一订单只取最新一条；`order_id IS NULL` 的窗口评价只展示、不入榜。
- 一名管理员管多个档口（决策 2）：本轮不动，仅在注释记录后续要改哪里。
- 迁移脚本（决策 3）：`docs/sql/migrate_platform_phase1.sql`，全部 `CREATE TABLE IF NOT EXISTS`。

## 第 0 步：开工前定三件事

执行时间：2026-12-17 15:47–15:49（CST）

### 执行前（information_schema）

```sql
SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='order_on_campus';
-- 10

SELECT table_name FROM information_schema.tables
WHERE table_schema='order_on_campus'
  AND table_name IN ('t_merchant_score','t_ranking_snapshot','t_complaint','t_merchant_license');
-- 空（0 行）
```

### 执行

```bash
docker exec -i ooc-mysql mysql -uroot -proot order_on_campus < docs/sql/migrate_platform_phase1.sql
```

### 执行后

| 检查项 | 结果 |
|---|---|
| 表总数 | 10 → **14** |
| 4 张新表 | `t_merchant_score` ✅ / `t_ranking_snapshot` ✅ / `t_complaint` ✅ / `t_merchant_license` ✅ |
| 第二次执行 | `mysql_exit=0`，表总数仍 **14**（幂等） |
| 中文注释 | `information_schema` HEX 校验为合法 UTF-8（如 `E68A95...`），不是 `3F` 问号 |
| 唯一键 | `t_merchant_score.uk_window_date(window_id,biz_date)` ✅；`t_ranking_snapshot.uk_period_scope_window(period_key,scope,scope_id,window_id)` ✅ |

### 对原方案 DDL 的修正

`t_ranking_snapshot.scope_id` 原方案 `bigint NULL`（global 用 NULL）→ 改为 **`bigint NOT NULL DEFAULT 0`**（global 固定 0）。

原因：MySQL 唯一索引对 NULL 不去重，多行 `scope_id=NULL` 不会触发唯一冲突；且 `DELETE ... WHERE scope_id = NULL` 永不匹配。第 2 步「先删后插」的幂等会失效。修正后 `uk_period_scope_window` 才真正生效。

## 第 1 步：评分快照

执行时间：2026-12-17 15:56–16:04（CST）

### 口径修正（与方案原文不同，必须记录）

方案 3.3 写「先验 m 对当天已存在记录取平均」。这会让**同一天第二次重跑**把第一次的结果算进 m，
所有无评价档口的分数都会变，与验收④「连跑两次值不变」冲突。实现改为：
**m = 今天之前最新一天的全站均分；无历史快照时用 3.0 冷启动。** 同一天内 m 恒定，重跑幂等。

### 实现清单

| 文件 | 内容 |
|---|---|
| `TEvaluationMapper.selectAggByWindow` | 只统计 `order_id IS NOT NULL`；`ROW_NUMBER()` 按订单取最新一条；90/180 天权重 1.0/0.5/0.2 |
| `TMerchantScore` / `TMerchantScoreMapper` | 快照实体；`upsert`（唯一键冲突整行覆盖）；`selectPriorMeanBefore`；`selectLatestSnapshots`（列表批量回填） |
| `ScoreRecalcTask` | 每日 `0 10 3 * * ?`；`recalcToday()` 可手动调用；无历史先验用 3.0 |
| `ScoreController` | `GET /api/v1/windows/{id}/score`；`POST /api/v1/windows/scores/recalc`（system_admin，运维/验收用） |
| `TWindow` + `WindowController` | 增加非表字段 `score` / `ratingCount`；`/windows/all` 一次性查最新快照批量回填，不在循环里查库 |
| `MenuView.vue` | 档口条与标题栏显示评分 + 评价条数；无分显示「暂无评分」 |

### 验收① 手算 vs 接口（误差 ≤ 0.01）

命令（m=3.0，窗口 1/2）：

```sql
SELECT window_id, ROUND((20*3.0 + SUM(rating*w))/(20+SUM(w)),2) AS expect, COUNT(*) AS cnt
FROM (SELECT e.*, ROW_NUMBER() OVER (PARTITION BY order_id ORDER BY create_time DESC, id DESC) rn,
             CASE WHEN create_time >= DATE_SUB(NOW(), INTERVAL 90 DAY) THEN 1.0
                  WHEN create_time >= DATE_SUB(NOW(), INTERVAL 180 DAY) THEN 0.5 ELSE 0.2 END w
      FROM t_evaluation e WHERE order_id IS NOT NULL AND window_id IN (1,2)) t
WHERE rn=1 GROUP BY window_id;
```

| 窗口 | 手算 expect | 快照 final_score | API `score` | ratingCount |
|---|---|---|---|---|
| 1 | 3.10 | 3.10 | 3.10 | 4 |
| 2 | 3.11 | 3.11 | 3.11 | 3 |

✅ 误差 0。

### 验收② 先验平滑生效

造数（`content='T1-ACCEPT'`）：窗口 4 一条 5 星；窗口 6 三十条 4 星。重算后：

| 窗口 | 评价 | final_score |
|---|---|---|
| 4 | 1 条 5 星 | **3.10** |
| 6 | 30 条 4 星 | **3.60** |

✅ 单条 5 星（3.10）低于 30 条 4 星（3.60），先验权重 20 生效。

### 验收③ 时间衰减

把窗口 4 的评价 `create_time` 改到 120 天前（权重 1.0 → 0.5），重算：

- 修改前：3.10
- 修改后：**3.05** ✅ 分数下降

### 验收④ 幂等

同一天连跑两次 `POST /api/v1/windows/scores/recalc`，对 6 行快照逐字段对比（排除 `calc_time`）：

```bash
diff /tmp/snap1.txt /tmp/snap2.txt && echo "IDEMPOTENT"
# IDEMPOTENT: values identical；COUNT(*)=6
```

✅ 行数与值均不变。

### 验收⑤ 同一订单去重

窗口 3 同一 `order_id` 插入两条评价（2 分钟前 5 星、当前 1 星），重算：

| 检查项 | 结果 |
|---|---|
| `rating_count` | **2**（原有 1 条 + 同单最新 1 条），不是 3 ✅ |
| `final_score` | 2.92（按最新 1 星计算；两条都算会是 3.02）✅ |

### 清理

```sql
DELETE FROM t_evaluation WHERE content='T1-ACCEPT';
```

重算后恢复：评价总数 10；窗口 3 → 3.02 / 1、窗口 4 → 3.00 / 0、窗口 6 → 3.00 / 0。

### 前端

- `npm run build` 成功（29.3s），产物 `MenuView-DfjJaWid.js` 含新评分文案；
- 静态产物已同步到 `Order_On_Campus_backend/src/main/resources/static`（并清掉 25 个旧哈希文件），重打 jar 后重启；
- `GET /assets/MenuView-DfjJaWid.js` → 200 且含「暂无评分」；
- **未做浏览器截图验证**：只验证到构建产物与接口数据，页面实际渲染需人工看一眼。

### 前端锚点修正

方案 3.5 写「`CanteenList.vue` 列表项右侧显示分数徽标」，但该页面列的是**食堂**（`canteenApi.list`），
不是档口，没有单档口分数可显示。评分展示放在 `MenuView.vue` 的档口条/标题栏（原本引用的
`w.avgRating` 后端从未返回，是空字段，本次一并换成 `score` / `ratingCount`）。

## 第 2 步：榜单

执行时间：2026-12-17 16:06–16:12（CST）

### 实现清单

| 文件 | 内容 |
|---|---|
| `TRankingSnapshot` / `TRankingSnapshotMapper` | 榜单快照实体；`deletePeriodScope` 先删后插 |
| `ScoreRecalcTask.buildWeeklyRanking` | 周一 `0 0 3 ? * MON`；排序口径 分数↓ → 评价条数↓ → windowId↑；global + 每个食堂各前 10 |
| `RankingController` | `GET /api/v1/rankings`；`POST /api/v1/rankings/rebuild?date=`（system_admin，运维/验收用） |
| `SaTokenConfig` | `GET /api/v1/rankings` 加入游客可读（否则前台榜单 401） |

### 口径说明

- **取数日期**：周榜任务 03:00 早于每日 03:10 重算，当天还没有快照，因此取「不晚于指定日期」的最近一个快照日（通常是周日），不是当天。`TMerchantScoreMapper.selectMaxBizDateOnOrBefore`。
- **周期键**：ISO 周 + `weekBasedYear`（跨年周安全），如 `2026-W51`。
- **名次与展示**：库里 `rank_no` 永远存真实名次；`displayOrder = rankNo<=3 ? rankNo : 4 + ((rankNo-4+weekIndex) % 7)`，只在接口层算。
- **global 的 scope_id = 0**（第 0 步修正），不用 NULL。

### 验收① 快照一致性

同一 `periodKey` 多次查询结果一致（只查快照表，不实时聚合）。W51 连续两次输出相同，共 6 条：

```json
[{"windowId":2,"rankNo":1,"displayOrder":1,"score":3.11},
 {"windowId":1,"rankNo":2,"displayOrder":2,"score":3.10},
 {"windowId":3,"rankNo":3,"displayOrder":3,"score":3.02},
 {"windowId":5,"rankNo":4,"displayOrder":6,"score":3.00},
 {"windowId":4,"rankNo":5,"displayOrder":7,"score":3.00},
 {"windowId":6,"rankNo":6,"displayOrder":8,"score":3.00}]
```

### 验收② 换周轮换

把 W51 的分数复制到 `2026-12-10`（W50），`POST /rankings/rebuild?date=2026-12-10` 后对比：

| 窗口 | rankNo | W50 displayOrder | W51 displayOrder |
|---|---|---|---|
| 2 | 1 | 1 | 1 |
| 1 | 2 | 2 | 2 |
| 3 | 3 | 3 | 3 |
| 5 | 4 | **5** | **6** |
| 4 | 5 | **6** | **7** |
| 6 | 6 | **7** | **8** |

✅ `rankNo` 不变、`displayOrder` 随周变化；前 3 名始终固定。

### 验收③ 查询不触发聚合、响应 < 100ms

5 次 `GET /rankings?scope=global&periodKey=2026-W51`：

```
0.012304s  0.010803s  0.011528s  0.009849s  0.010298s
```

✅ 均 < 100ms；代码路径只查 `t_ranking_snapshot` + 批量查窗口/食堂名称。

### 验收④ 空数据不 500

```bash
GET /api/v1/rankings?scope=canteen&canteenId=999&periodKey=2026-W51
HTTP=200  {"code":200,"msg":"ok","data":[]}
```

✅ 空数组，不报错。不传 `periodKey` 时默认本周（已实测返回 W51 数据）。

### 幂等

W50 连续重建两次：总行数 **12 → 12**；分组 `global 6 / canteen 1:2 / 2:2 / 3:2`。✅

### 清理

删除 W50 快照与 `2026-12-10` 合成分数；保留 W51（global 6 + canteen 6）。

## 第 3 步：投诉工单 + 信任卡

执行时间：2026-12-17 16:15–16:27（CST）

### 实现清单

| 文件 | 内容 |
|---|---|
| `TComplaint` / `TComplaintMapper` | 工单实体；近 30 天成立/食安统计、平均处理时长聚合 |
| `TMerchantLicense` / Mapper | 资质展示 |
| `SlotParser` | `"11:30-12:00"` + 日期 → 结束时刻；非法/起止相同 → null；跨零点 +1 天 |
| `ComplaintController` | 提交（写 system 通知给商户）、我的、商户/平台列表、处理（食安仅平台） |
| `TrustController` | `GET /api/v1/windows/{id}/trust` |
| `ScoreRecalcTask` | 接入准时率与惩罚：`final = 0.85*bayes + 0.15*(5*(1-penalty))` |
| `application.yml` | `app.score.*` 全部可调参数 |
| `MenuView.vue` | 档口页「信任卡」弹层，缺数据显示「暂无数据」 |

### 验收① 投诉闭环与权限

学生 `t3test` 提交两条窗口 1 投诉：

| 投诉 | 类型 | 商户列表可见 | 商户处理结果 |
|---|---|---|---|
| id=1 | food_safety | ✅ | **HTTP 200 + 业务码 403**「食品安全类投诉仅平台可判定」 |
| id=2 | quality | ✅ | **200**「处理完成」 |

平台（system_admin）处理 id=1 食安投诉 → **200**。提交时写入 2 条 `t_notification`（user_id=13，type=system）。

状态码口径实测（`curl -w "%{http_code}"`）：商户处理食安投诉返回 **HTTP 200**，响应体
`{"code":403,"msg":"食品安全类投诉仅平台可判定"}`——**403 是业务码，不是 HTTP 状态码**，
与 SaToken 异常处理的项目统一风格一致；前端按 `res.code` 判断。

### 验收② 惩罚接入评分（可量化降幅）

窗口 1 贝叶斯分 3.10。处理两条投诉均为「成立」（1 条食安 + 1 条质量）后重算：

- 惩罚 `penalty = min(1, 0.2×2 + 0.5×1) = 0.900`
- `final = 0.85×3.10 + 0.15×5×(1−0.9) = 2.635 + 0.075 = **2.71**`
- 处理前（无惩罚）：`0.85×3.10 + 0.75 = **3.39**`
- **降幅 3.39 → 2.71（-0.68）** ✅

> 注：公式中食安投诉同时计入「成立投诉数」和「食安成立数」，所以 2 条成立（含 1 条食安）= 0.2×2 + 0.5×1 = 0.9，不是 0.7。

### 验收③ SlotParser 单测

`./mvnw -B test`：**Tests run: 5, Failures: 0, Errors: 0**（0.070s）。覆盖：正常时段、null/空白、非法格式、跨零点、起止相同。

### 验收④ 信任卡缺数据

窗口 4（无投诉、无资质）清理后的响应：

```json
{"code":200,"msg":"ok","data":{"score":3.30,"ratingCount":0}}
```

`ontimeRate` / `complaints30d` / `avgHandleHours` / `license` 均缺失。项目全局 Jackson 为 `non_null`，
**null 字段在 JSON 里表现为字段缺失**；前端统一按 `undefined`/缺失显示「暂无数据」。

前端产物 `MenuView-CO_tMVfS.js` 含「暂无数据」文案，HTTP 200。

窗口 1 在投诉成立后：`complaints30d=2`、`avgHandleHours=0.0`（刚处理完）、`score=2.71`。

### 准时率集成验证

当前库内状态 3 订单最新 `create_time=2026-09-28`，全部超出 30 天窗口 → `ontime_rate=null`（缺数据）。
临时把订单 1 改到今天 11:00 取餐 11:35（时段 11:30-12:00），重算 → `ontime_rate=1.000`；还原后重算 → `null`。✅

### 数据清理

删除两条测试投诉、测试学生 `t3test`、2 条测试通知；重算后窗口分恢复无惩罚值（3.39/3.39/3.32/3.30…），并重建 W51 周榜（12 行）。

## 第 4 步：备餐建议助手

执行时间：2026-12-17 16:30–16:40（CST）

### 实现清单

| 文件 | 内容 |
|---|---|
| `TOrderMapper.selectDailyPrepQuantities` | 最近 28 天、status IN (2,3)，按业务日汇总 `SUM(quantity)` |
| `PrepSuggestionServiceImpl` | 排序取 p50/p90；`samples < 8` 不给建议；RestClient 调 DeepSeek；失败降级 |
| `PrepSuggestionVO` | `suggestQty/p50/p90/samples/advice/degraded` |
| `PrepController` | `GET /api/v1/prep/suggestion?windowId=&date=`；商户只能查本食堂 |
| `application.yml` | `app.llm.*`（api-key 来自 `.env` 的 `DEEPSEEK_API_KEY`） |
| `.env` / `.env.example` | 复用 ai-qa 的 DeepSeek key；示例文件只放占位符 |

### 取数口径修正（与方案 6.1 不同）

方案原文按 `(DATE(create_time), window_id, pickup_time_slot)` 分组。但接口没有时段参数、
建议量是「当天备多少」，按时段分组会把不同时段混进同一个分布，统计口径不成立。
实现改为**按业务日汇总**（跨时段求和）：`GROUP BY DATE(o.create_time)`，取 `date` 之前 28 天（不含当日）。

### 验收① 有足够样本：suggestQty == p90

测试数据：把窗口 1 的 8 个有效订单铺到最近 8 天，每日份数 `[2,4,2,2,2,2,3,2]`。
排序后 p50=第 4 位=2，p90=第 8 位=4。

```json
{"code":200,"msg":"ok","data":{
  "suggestQty":4,"p50":2,"p90":4,"samples":8,
  "advice":"1号窗口小吃按 p90 备 4 份，另留 1 份余量，合计备 5 份。开餐后 1 小时内若售出超过 3 份，立即补货 2 份；若售出不足 2 份，则不再补货。",
  "degraded":false}}
```

**耗时 0.764s** ✅（< 2s）

### 验收② 样本不足：只返回 samples，degraded=false

窗口 2 只有 3 个样本：

```json
{"code":200,"msg":"ok","data":{"samples":3,"degraded":false}}
```

`suggestQty/p50/p90/advice` 均缺失（全局 `non_null`）。**数据不足不是降级**，
不调用模型、不标 `degraded=true`。

### 验收③ 错误 key：仍 200 且 degraded=true

起 8097 临时实例，命令行覆盖 `--app.llm.api-key=sk-invalid-test-key`：

```json
{"code":200,"msg":"ok","data":{"suggestQty":4,"p50":2,"p90":4,"samples":8,"degraded":true}}
```

**耗时 0.401s**；`advice` 缺失。无重试。验证后 8097 实例已停止。

### 验收④ 响应时间

- 正常（含一次真实模型调用）：**0.764s**
- 降级（key 错误）：**0.401s**

均 < 2s ✅

### 测试数据还原

用临时表备份窗口 1/2 的 status=3 订单的 `window_id` 与 `create_time`，测完逐行还原并删除临时表：
窗口 1 恢复 7 条、窗口 2 恢复 4 条，日期范围回到 2025-06-15 ~ 2026-09-28；重算后准时率恢复 null、分数恢复 3.39。

### 说明

- **key 未进仓库**：写在 `.env`（gitignored），`.env.example` 只有占位符；代码日志不打印 key。
- 失败处理：连接超时 2s / 读超时 4s；超时、非 200、解析失败、空内容都走降级，不重试。
- 本步无前端要求，未做页面；接口需登录（`canteen_admin` / `system_admin`）。

## 演示补充（2026-12-17）

- **学生端榜单页**：新增 `/rankings`（`RankingView.vue`），支持全站榜与各食堂榜、前 3 高亮、
  按 `displayOrder` 展示；顶部导航增加「本周榜单」入口，游客可访问。
- **食堂列表分数徽标**：`CanteenList.vue` 取 `/windows/all` 的最新评分，按食堂求档口均分，
  卡片右上角显示（无分不显示）。
- **资质演示数据**：`docs/sql/demo_platform_phase1.sql` 为窗口 1/2/3 各写一条演示资质
  （非真实许可证号，可重复执行）；信任卡已能返回 `license`。
- **演示前提醒**：投诉链路建议现场提交；准时率演示需把一条已取餐订单挪到近 30 天，
  命令写在 `demo_platform_phase1.sql` 末尾的注释里。
- **验证**：`/rankings` 路由 200；`RankingView-Sd07ahg8.js` / `CanteenList-ysDcFaNu.js` 均 200
  且包含对应文案；`GET /windows/1/trust` 已返回 license。

### 页面化演示入口（2026-12-17 补充）

不再需要 Swagger/curl 复制 token，常用操作都有页面：

| 功能 | 页面 | 说明 |
|---|---|---|
| 学生提交投诉 | 订单详情 `/orders/{id}` | 状态 2/3 显示「投诉本单」，选类型 + 填内容即可 |
| 商户/平台处理投诉 | `/admin/complaints`、`/system/complaints` | 列表、状态筛选、处理弹窗；食安类商户提交会被业务码 403 拒绝 |
| 商户/平台备餐建议 | `/admin/prep`、`/system/prep` | 选窗口 + 日期 → 生成 p50/p90/建议 |
| 平台运维 | `/system/ops` | 「重算今日评分」「重建本周榜单」按钮 |

配套修复：
- `/rankings` 加入前端路由白名单，游客不再被踢回登录页；
- 前端不再把业务码 403 当成登录过期（之前的实现会让商户处理食安投诉时被强制登出）；
- 新页面路由 200，`ComplaintManage` / `PrepSuggestion` / `PlatformOps` / `OrderDetail` 产物均 200 且包含对应文案。

## 可还原演示订单脚本（2026-12-17 实测）

**文件**
- `docs/sql/demo_orders_prepare.sql`：灌 14 天 × 2 单（28 单）
- `docs/sql/demo_orders_restore.sql`：只删 `order_no LIKE 'DEMO-%'`
- `scripts/demo-orders.sh`：`prepare|restore` 包装，自动触发重算/重建

**用法**
```bash
bash scripts/demo-orders.sh prepare
bash scripts/demo-orders.sh restore
```

**prepare 实测**
- 28 单 / 14 天，日期为「今天前 15 天 ~ 前 2 天」，全部落在 28/30 天窗口内；
- 每天总量在 120–220 波动，其中 210、220 两天偏高，保证 p90 ≠ p50；
- 使用真实学生 `2024000` + 窗口 1 的真实菜品，价格/名称从 `t_dish` 取，不写生成列；
- 2 单晚到 15 分钟 → `ontime_rate = 26/28 = 0.929`；
- 重算后备餐接口：`samples=14`、`p50=150`、`p90=210`、`suggestQty=210`，模型建议耗时 **1.33s**；
- 信任卡：`ontimeRate=0.929`。

**restore 实测**
- DEMO 订单 0 条、DEMO 明细 0 条，订单总数回到 **40**；
- 重算后 `ontime_rate` 回到 `NULL`，备餐 `samples=0`；
- 重建本周榜单成功。

**注意**
- 脚本不碰投诉。窗口 1 当前基线是 **final=3.24 / penalty=0.2**，因为库里有一条用户提交并成立的质量投诉（id=6，内容「米饭太少」）；不是脚本造成的。
- 演示订单不是真实订单，勿用于统计或对外宣称。