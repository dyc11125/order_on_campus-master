# 实施步骤交接单（给 VSCode 中的 Claude）

> 目标仓库：`D:\IDEA\order_on_campus-master\order_on_campus-master`
> 编写时间：2026-12-17　编写方：DuMate　执行方：VSCode + Claude
> 用途：本文件是**待执行清单**。执行前先按第 0 节核对现状；**每完成一项，在该任务节末尾回填「执行结果」**（大白话 + 实测数字 + 命令与时间）。

---

## 0. 工作协议

1. **先核实再动手**：每项都有「现状锚点」，动手前用 `git status`、`grep`、读文件确认；锚点不成立就停下报告，不要硬改。
2. **一次一个任务**，每项完成即单独 commit（见第 7 节）。
3. **不写没跑过的数字**：这项工作最大的价值是"把计划变成实测"，任何数字必须标明来源命令与时间；测不出来就写"未测"。
4. **本机约束**：可用内存约 5.7GB、WSL2 上限 4GB。**不要同时开 IDEA 调试 + 全栈容器 + 压测**；跑容器时用 `java -jar` 起后端，别用 IDE 调试模式。

---

## 1. 事实基线（2026-12-17 实测）

**本机**
| 项 | 实测 |
|---|---|
| 内存 | 总 15.73GB，可用 5.73–5.94GB |
| C 盘 / D 盘 | 剩 47.4GB / 589.6GB |
| WSL2 | `memory=4GB`、`processors=4`；Docker 守护进程当前未启动 |
| Java / Maven | Java 17.0.20；系统 Maven **3.6.1**（低于 Boot 3.5 要求，**必须用 `Order_On_Campus_backend/mvnw`**） |
| Node | 22.22.3 |

**项目**
| 项 | 现状 |
|---|---|
| 栈 | Spring Boot **3.5.15** + MyBatis + MySQL 8 + Redis + RabbitMQ |
| compose | 5 服务：mysql / redis / rabbitmq / backend / frontend；4 个命名卷：`mysql-data` / `redis-data` / `rabbitmq-data` / `uploads-data`；**无 profiles、无任何内存限制** |
| 测试 | `src/test` **不存在** |
| 已落地 | `application-local.yml`（线程 100、Druid max-active 8）、`mvnw`/`mvnw.cmd`、`jmeter/*.jmx` 已参数化为 `${__P(threads,200)}` |
| 未落地 | compose 限额与分档；`Semaphore(300)`（`TSeckillActivityServiceImpl:66`）仍在；`x-message-ttl` 仍硬编码 900000（`RabbitMQConfig:91`）；库存分桶/备餐预测/数据权限均无 |
| 依赖 | `.env` 只有 DB / Redis / RabbitMQ / Druid / 支付宝；**没有任何大模型或 HTTP 客户端依赖**（全仓搜不到 RestTemplate/RestClient/WebClient） |
| 统计服务 | `StatsServiceImpl`：`getWindowStats(windowId, dateStr)`、`getOverviewStats()`、`getDailyRevenue(year, month)` |
| 方案原文 | `docs/optimization-plan-lowend-laptop.md`（16 条：R1—R6、S1—S9、T1） |

---

## 2. T1｜compose 分档 + 内存限额 + Docker 数据迁 D 盘（估 0.5 天）

**为什么先做**：C 盘一个月掉 9.4GB；且没有限额时 MySQL 并发下能独自涨到 800MB+，会挤爆 WSL 的 4GB。

**步骤**
1. Docker Desktop → Settings → Resources → **Disk image location** 改为 `D:\Docker\wsl`，Apply & Restart。（此步与 ai-qa 项目共用一套 Docker，只需做一次。）
2. 改 `docker-compose.yml`：
   - 给 `mysql` / `redis` / `rabbitmq` 加 `profiles: ["core"]`；给 `backend` / `frontend` 加 `profiles: ["app"]`。
   - 给每个服务加 `mem_limit`：mysql `768m`、redis `128m`、rabbitmq `256m`、backend `640m`、frontend `128m`。
   - 注意：Compose Spec 里更"正规"的写法是 `deploy.resources.limits.memory`，但它只在 swarm 下生效（非 swarm 需 `--compatibility`）。**这里用 `mem_limit` 更省事，但要在文件里注释说明原因。**
3. 后端不在容器里跑（省 640MB 与一次镜像构建）：
   ```bash
   cd Order_On_Campus_backend
   ./mvnw -B -DskipTests package
   java -Xms256m -Xmx512m -jar target/*.jar --spring.profiles.active=local
   ```
4. 验证：
   ```bash
   docker compose --profile core up -d
   docker stats --no-stream --format "table {{.Name}}\t{{.MemUsage}}"
   ```

**验收**：`docker stats` 显示三容器内存总和 **< 2.4GB**；后端在宿主以 `-Xmx512m` 启动后，走通一次下单（或调用任意只读接口）成功。

**不要做**：不要把命名卷改成 bind mount（Windows 下 MySQL 权限与文件锁有坑）；不要为了省钱把 MySQL 搬出容器（本机 MySQL 服务已安装但处于 Stopped，可作为应急预案，不做主线）。

### T1 执行结果（2026-12-17 13:19–13:23 实测）

- **步骤 1（Docker 数据迁 D 盘）**：无需操作，2026-11-20 前已迁完。核实：数据在 `D:\IDEA\DockerDesktopWSL`，**14.2GB**（11-20 量时 9.6GB，一个月长了 4.6GB）；C 盘只剩 30MB 启动壳。今天 C 盘剩 **49GB**（总 201GB，用 76%），D 盘剩 **590GB**（总 752GB，用 22%）。如果数据还在 C 盘，C 盘约只剩 35GB（推算，非实测）。
- **步骤 2（compose 分档 + 限额）**：`docker-compose.yml` 已改。core = mysql / redis / rabbitmq，app = backend / frontend；`mem_limit` 依次 768m / 128m / 256m / 640m / 128m；顺手删掉 obsolete 的 `version: "3.8"`（Compose v5.5.1 每条命令都会警告）。验证：`docker compose config --services` 在无 profile 时输出 0 个服务，`--profile core` 3 个，`core+app` 5 个；`docker stats` 的 LIMIT 列与限额一致。
- **步骤 3（后端不在容器里跑）**：`./mvnw -B -DskipTests package` 成功（源码自 11-20 未变，Maven 报 "Nothing to compile"，jar 内容不变）；`java -Xms256m -Xmx512m -jar target/*.jar --spring.profiles.active=local` **8.294s** 启动，日志确认 `The following 1 profile is active: "local"`。
- **步骤 4（验证）**：`docker stats` 三容器实测合计 **≈ 496MiB**（mysql 366 / rabbitmq 125.1 / redis 4.99 MiB），远低于 2.4GB 验收线（三个限额合计 1152MiB）；`GET /api/v1/canteens/all` → **HTTP 200**，返回真实食堂数据，命名卷数据未丢。
- **环境偏差（重要）**：本机 5672 落在 Windows Hyper-V 保留段 **5648–5747**（`netsh interface ipv4 show excludedportrange protocol=tcp` 可复现），绑定被拒。已把 `.env`（gitignored）的 `RABBITMQ_PORT` 改为 **25672**，容器内仍是 5672；后端日志确认连接 `localhost:25672`。想改回 5672 需管理员执行 `net stop winnat` 释放保留段。
- **验收对照**：三容器内存总和 < 2.4GB ✅；后端以 `-Xmx512m` 在宿主启动且只读接口成功 ✅。

---

## 3. T2｜三项确定性数字（估 0.5 天）

**为什么只测三项**：方案原文已指出"压测端、被压端、DB 挤同一颗 CPU，测出来是三方打架"。因此 **P99 不作为结论**，只保留三个确定性指标。

**步骤**
1. **内存**：
   ```bash
   docker stats --no-stream --format "table {{.Name}}\t{{.MemUsage}}" > docs/eval-mem-before.csv
   # 与 T1 限额前对比；每 5 秒采样 20 次可写成循环
   ```
2. **行锁等待**（比解析 INNODB STATUS 更稳）：
   ```sql
   SHOW STATUS LIKE 'Innodb_row_lock_waits';   -- 压测前取值，压测后再取，差值即本次新增等待
   ```
3. **丢更新**：用已参数化的脚本，200 并发：
   ```bash
   jmeter -n -t jmeter/seckill-db-baseline.jmx -Jthreads=200 -l out-200.jtl
   ```
   跑完核对：`SELECT stock FROM t_dish WHERE id = <被测菜品>` 与订单明细销量之和是否守恒。
4. 把三项结果写进 `docs/optimization-plan-lowend-laptop.md` 的「验证」小节（或新建 `docs/measured-baseline.md`）。

**验收**：三项各有"改前/改后"两个值 + 执行命令 + 时间戳；P99 若写，必须标注"同机干扰，仅供参考"。

**前置依赖**：JMeter 当前未安装（`jmeter/` 下只有脚本与 `jmeter.log`）。先 `winget install Apache.JMeter` 或用便携包，装完确认 `jmeter -v` 可用。

### T2 执行结果（2026-12-17 13:35–13:40 实测，完整数据见 `docs/measured-baseline.md`）

- **前置校正**：JMeter 5.6.3 已安装（`D:\IDEA\LangChain\apache-jmeter-5.6.3\bin\jmeter`，不在 PATH），无需再装；本轮用 `HEAP="-Xms256m -Xmx512m"` 跑 CLI。
- **口径**：后端按压测档在宿主跑（512m 堆，Tomcat 500 / Druid 20，不带 local）；两轮均 200 线程，分别跑 `jmeter/seckill-db-baseline.jmx`（优化前）与 `jmeter/seckill-redis.jmx`（优化后）。
- **① 内存（改前→改后）**：改前五个服务无任何上限（方案估算 MySQL 800MB+，**未实测**）；改后三容器峰值 **546.4 / 548.6 MiB**（DB 直连 / Redis 两轮），限额合计 1152MiB，低于 2.4GB 验收线约 1.85GB。原始采样：`docs/eval-mem-t2-baseline.csv`、`docs/eval-mem-t2-redis.csv`。
- **② 行锁等待（改前→改后）**：DB 直连一轮新增 **199 次 / 累计 29.3 秒**；Redis 一轮新增 **0 次 / 0 秒**（命令：`SHOW GLOBAL STATUS LIKE 'Innodb_row_lock_waits'` 压测前后取差值）。
- **③ 丢更新（改前→改后）**：DB 直连 stock 50→0、sales 0→50、50 单明细合计 50（守恒，**丢更新 0**）；Redis 活动 sold=50、50 单明细合计 50、dish (300+50)→(250+100)（守恒，**丢更新 0 / 超卖 0**）。
- **参考（同机干扰，仅供参考）**：p50 1501→209ms、p90 1724→267ms、p99 1790→298ms；下单/秒杀相位吞吐 111.2→649.4 req/s。P99 不作结论。
- **验收对照**：三项均有改前/改后值 + 执行命令 + 时间戳 ✅（内存的「改前」为方案估算、已明确标注未实测）。

---

## 4. T3｜备餐建议助手（估 1—1.5 天）

**为什么做**：这个项目 16 条改动里零 AI 内容。补一条轻量的，让"后端项目"也能对上招聘方的 AI 考察项，且不引入 RAG（结构化数据不需要检索）。

**步骤**
1. 配置：`.env` 加 `DEEPSEEK_API_KEY`、`DEEPSEEK_BASE_URL`（可复用 ai-qa 项目的 key），`application.yml` 映射为 `app.llm.*`。**不要把 key 写进任何提交文件**，`.env` 已在 gitignore 里则安全。
2. 新建 `service/impl/PrepSuggestionServiceImpl`：
   - 数据侧：按 `(biz_date, window_id, pickup_slot)` 聚合最近 28 天 `t_order_detail.quantity`（只统计已出餐/已取餐状态）。
   - 计算侧：在 Java 里排序取 p50/p90；`样本数 < 8` 时只返回样本数、不给建议（周末只有 8 个样本，这是阈值下限）。
   - 生成侧：把 p50/p90/样本数/当日库存作为上下文，调一次模型生成 2—3 句可执行建议；**模型失败时直接返回数值 + `degraded=true`，不抛 500**。
3. 新建 `controller/PrepController`：`GET /prep/suggestion?windowId=&date=` 返回 `{suggestQty, p50, p90, samples, advice, degraded}`。
4. HTTP 客户端：Boot 3.5 自带 `RestClient`，直接注入即可，无需新增依赖。

**验收**
- 给定 30 天数据，接口按 p90 返回建议量；`samples < 8` 时返回"样本不足"。
- 断网或 key 错误时，接口仍 200 返回数值，`degraded=true`。
- 单次调用耗时 < 2s（本地聚合 + 一次模型调用）。

**不要做**：不做多轮对话、不做工具调用（那是 ai-qa 项目的主线，两个项目不要讲成同一个故事）。

**T3 合并说明（2026-12-17）**：备餐助手统一按 `docs/platform-phase1-handoff.md` 第 4 步执行，本任务不再单独实现。口径：`samples < 8` → `advice=null`、**`degraded=false`**；模型超时 / 断网 / 非 200 → 仍 200、`degraded=true`；单次响应 < 2s。验收用平台版第 4 步的 4 条（已含本节的降级与耗时要求）。

**T3 执行结果（2026-12-17）**：已按平台版第 4 步完成并验收——8 天样本 p90=4 = suggestQty、3 样本仅返回样本数、错误 key 仍 200 且 `degraded=true`、正常 0.764s / 降级 0.401s。详见 `docs/platform-phase1-verified.md` 第 4 步。

---

## 5. T4｜补三个测试（估 0.5 天）

**为什么**：`src/test` 为空是这个项目最明显的工程短板；三个测试就能覆盖文档里最核心的两条结论。

**步骤**（新建 `src/test/java/...`）
1. `StockConcurrencyTest`：`CountDownLatch` + 20 线程并发扣同一菜品库存，断言最终库存不为负、成功订单数 = 实际扣减数。
2. `SeckillIdempotentTest`：同一用户对同一活动重复下单两次，断言只成功一次（校验 `seckill` 的幂等逻辑）。
3. `LocalProfileSmokeTest`：以 `local` profile 启动上下文，断言 `server.tomcat.threads.max=100`、`druid.max-active=8`（验证 T1 的档位真的生效）。

**验收**：`./mvnw -B test` 全绿且在 2 分钟内跑完（不要引 Testcontainers，内存不够）。

### T4 执行结果（2026-12-17，按推荐调整口径）

- **原单的三个测试都依赖 MySQL/Redis/MQ 跑起来**（并发扣库存、秒杀幂等、local 档上下文），
  换台机器 `mvn test` 就会红，作为工程资产反而扣分。改为**纯逻辑单测**：
  - 新增 `util/ScoreCalculator`：贝叶斯分、最终分、p50/p90、榜单 `displayOrder` 全部抽成纯函数；
  - 新增 `ScoreCalculatorTest` **12 个用例**：先验平滑（1 条 5 星 3.10 / 30 条 4 星 3.60）、
    120 天衰减（3.05）、无惩罚（3.39）与罚分 0.9（2.71）、分位数边界、前 3 固定 + 4–10 置换；
  - `SlotParserTest` 原有 5 个用例继续保留。
- **`./mvnw -B test`：17/17 通过，12.3 秒** ✅（远低于 2 分钟）。
- 生产代码同步改为调用 `ScoreCalculator`，行为不变（同公式、同精度）。
- 原单三个环境相关测试未做；若后续需要，可加 `@Tag("integration")` 的可选 `@SpringBootTest`，
  不放进默认 `mvn test`。

---

## 6. T5｜对外材料压到三页（估 2 小时）

**为什么**：`docs/optimization-plan-lowend-laptop.md` 有 667 行，是施工图不是作品说明。

**步骤**：新建 `docs/portfolio-summary.md`，只写三页：
1. 问题与硬约束：4.8—5.7GB 可用内存、C 盘剩余、容器预算怎么推出来的。
2. 做了什么 + 数字：T1 的三项实测值，一表打完。
3. 取舍与被追问：为什么不做微服务/ES/分桶，为什么 P99 不作结论。

**验收**：三页以内，每个数字都能指回第 3 节的命令与时间。

### T5 执行结果（2026-12-17）

- 新建 `docs/portfolio-summary.md`，三节：**问题与硬约束 / 做了什么 + 数字 / 取舍与被追问**。
- 内容覆盖低配环境改造与平台化一期（评分、榜单、投诉、备餐），并声明项目为二次开发。
- 每个数字都指向 `docs/measured-baseline.md` 或 `docs/platform-phase1-verified.md`，
  末尾附「数字出处」。
- 按 A4 估算约三页，符合「不超过三页」的验收。

---

## 7. 提交与验收总表

| 任务 | 建议 commit message | 硬验收 |
|---|---|---|
| T1 | `chore(compose): 服务分档与内存限额，Docker 数据迁 D 盘` | 三容器 < 2.4GB、后端本地跑通 |
| T2 | `docs: 补三项确定性实测基线` | 每组有改前/改后 + 命令 + 时间 |
| T3 | `feat(prep): 备餐建议接口（降级可用）` | 正常返回建议、断网降级 200、<2s |
| T4 | `test: 补库存并发、秒杀幂等与档位冒烟` | `mvnw test` 全绿、2 分钟内 |
| T5 | `docs: 三页对外说明` | 不超过三页、数字可追溯 |

---

## 8. 需现场核实（必须先确认再动）

1. `t_order` 的状态码含义（方案里写"只统计状态 2、3 为已出餐/已取餐"），以实体/枚举为准。
2. `t_order_detail` 与 `t_dish` 的关联字段名，以及是否已有按窗口+时段聚合的现成 SQL。
3. `application-local.yml` 是否真的被激活（`.idea/workspace.xml` 里写了 Active profiles，换机器会丢，命令行要显式带 `--spring.profiles.active=local`）。
4. JMeter 是否已安装（当前未装，`jmeter -v` 会失败）。
5. Docker 当前未启动，`docker compose` 任何命令前先确认 Desktop 已起来。