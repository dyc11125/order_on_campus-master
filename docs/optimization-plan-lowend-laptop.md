# 轻薄本约束下的优化方案与设计点对比

> 对象：`Order_On_Campus`（Spring Boot 3.5 + Vue 3，单体 + MySQL/Redis/RabbitMQ）
> 硬件基线：联想 83AL / i5-13500H / 16GB / UMIS 1TB SSD / Iris Xe 核显 / Win11 家庭版
> 实测时间：2026-11-19 21:40（内存与磁盘为浮动值）
> 文档定位：先摆约束，再逐条说明「改哪一处、为什么是这一处、花多少资源、怎么验证」，最后给落地顺序与不做清单

---

## 一、硬件事实

| 项 | 实测值 | 对项目的直接含义 |
|---|---|---|
| CPU | i5-13500H，4P+8E / 12 核 16 线程，基频 2.6GHz | 算力够；轻薄本功耗墙下持续高负载会降频 |
| 内存 | 15.7GB 物理，**可用 4.8GB**（已占 10.9GB） | 第一硬约束，所有取舍围绕它 |
| 系统盘 | C: 200GB，**剩 56.8GB** | 容器镜像与构建缓存会持续涨 |
| 数据盘 | D: 751.6GB，剩 595.4GB | 应承接 Docker 数据 |
| GPU | Intel Iris Xe 核显（共享显存） | 无 CUDA，不做本地模型/向量检索 |
| 虚拟化 | WSL2：`memory=4GB` `processors=4`（`~/.wslconfig` 自设） | 所有容器共享这 4GB，且已接近上限 |
| 运行环境 | JDK 17.0.20、Docker 29.8.0、Node、Maven **3.6.1** | Maven 版本低于 Spring Boot 3.5 要求（3.6.3+） |
| 未安装 | JMeter（`jmeter/` 下只有脚本与结果） | 压测无法按 README 原样执行 |
| 常驻占用 | Memory Compression 941MB、explorer 532MB、MsMpEng 374MB、DuMate 442MB、sqlservr 187MB | 其中 SQL Server 与本项目无关，可关 |

---

## 二、约束推导：三个真约束，一个假约束

**真约束 1：宿主可用内存只有 4.8GB。**
全量起容器 + IDEA + 压测时，各组件峰值相加会超支。这也是为什么「配置层面小幅收敛」比「重构架构」优先级更高——前者立刻见效。

**真约束 2：WSL2 的 4GB 是硬顶，而 `docker-compose.yml` 目前零内存限制。**
4GB 要同时装下容器总量 + Docker 守护 + WSL 内核，容器侧实际预算只有 2.2–2.4GB。当前 `docker-compose.yml` 五个服务都没有 `memory` 限制，MySQL 在并发下可独自长到 800MB 以上。

**真约束 3：系统盘只剩 56.8GB。**
镜像、构建层、WSL 的 vhdx 都是只增不减的项；Docker Desktop 默认把数据放在 `C:\Users\<user>\AppData\Local\Docker\wsl`。

**假约束：CPU 不够用。**
16 线程对这个项目绰绰有余。真正的麻烦不在算力，而在**测量方法**：压测端（JMeter）、被压端（Spring Boot）、数据库（MySQL 容器）挤在同一颗 CPU 上，500 并发时三者的 GC 与调度互相污染——测出来的是「三方打架的结果」，不是「应用的瓶颈」。

内存账（量级估算，非逐项实测）：

| 组件 | 空载 | 峰值 |
|---|---|---|
| MySQL 8 容器 | 300–400MB | 600–800MB |
| RabbitMQ 3.13 management | 150–250MB | 300MB+ |
| Redis 7 alpine | 10–20MB | 50MB |
| Docker Desktop + WSL 守护 | 800MB–1.2GB | 同 |
| 后端 JVM（当前无堆参数） | 300MB | 压测时 1–1.5GB |
| IDEA | 1.2–1.8GB | 同 |
| JMeter CLI | 600MB | GUI 再加 300–500MB |
| 浏览器（含大屏页） | 200–400MB | 同 |

结论：全量起 + IDEA + 压测 ≈ 5.5–7GB，超出 4.8GB 可用量，必然换页、降频，压测数据不可信。

---

## 三、架构对比

现状：

```
宿主 Windows（可用 4.8GB）
 ├─ IDEA（1.2–1.8GB）
 ├─ java -jar 后端（堆上限默认 ~4GB，压测时实测 1–1.5GB）
 ├─ JMeter GUI 500 线程（与后端、MySQL 抢同一颗 CPU）
 └─ WSL2（memory=4GB，未设容器限额）
      ├─ mysql:8.0            ← 可独占 800MB+
      ├─ redis:7-alpine
      └─ rabbitmq:3.13-mgmt   ← 常态在线，只因 queue 监听器需要
```

目标：

```
宿主 Windows（可用内存目标：≥1.5GB 冗余）
 ├─ IDEA（按需开）
 ├─ java -jar 后端（-Xmx512m，日常 100 线程 / 8 连接）
 └─ WSL2（配额 4GB，容器预算 2.3GB）
      ├─ mysql:8.0     limit 768M（performance_schema=OFF）
      ├─ redis:7       limit 160M（noeviction）
      └─ rabbitmq:3.13 limit 384M ← profile=mq，仅秒杀/超时联调时启动
压测：JMeter CLI 200 并发（堆 512m）+ jtl 归档；快速摸点用 hey
数据：D:\docker（镜像与卷）
```

---

## 四、设计点对比总表

编号规则：R = 运行环境（不改业务语义）、S = 设计点（改代码，但可在单机验证）、T = 工程化。

| 编号 | 现状 → 目标 | 为什么改这一处 | 资源收益（量级） |
|---|---|---|---|
| R1 | 五服务全启 → 按链路 profile 启停 | RabbitMQ 只服务秒杀落库与订单超时两条链路，却常态占 150–250MB；删掉会破坏启动，停默认启动才对 | 省 200–300MB |
| R2 | 无容器限额 → 逐容器限额 + MySQL 低配参数 | MySQL 是唯一会随并发膨胀到上限的容器；关 `performance_schema` 比压 buffer pool 更划算 | 省 300–500MB |
| R3 | Docker 数据在 C → 迁到 D | C 剩 56.8GB，容器层只增不减；D 闲置 595GB | 释放 5–15GB 系统盘 |
| R4 | 500 线程 / 20 连接 / 无堆参数 → 双档配置 | 500 线程是压测档位不是运行档位，每线程栈 + GC 预留可吃掉一半可用内存 | 省 0.6–1GB |
| R5 | JMeter GUI 500 并发 → CLI 200 并发 + 偏差声明 | 问题是同机测量，不是并发不够；200 并发的结论更可解释 | 省 400–600MB，噪声显著下降 |
| R6 | Maven 3.6.1 / 无 Node 堆限制 → 3.9.x + 1.5GB | 版本不达标会在换启动方式时突然报错，成本 5 分钟 | 构建峰值可控在 1.5GB |
| S1 | `Semaphore(300)` 单机 → Redis 令牌桶 | 单机信号量在多实例下放行量变 300×N；Redis 已在，零新增组件 | 每请求 +1 次 RTT |
| S2 | 巡检快照存进程内 → Redis Hash | 多实例下两个巡检查各自快照，互相看不见对方告警 | 每分钟 2 次写 |
| S3 | 单行扣库存 → 库存分桶 | 校园真实高并发是饭点抢同一批菜，比秒杀更贴合业务 | 需 +1 张表 |
| S4 | 时段统计只展示 → 备餐量建议 | 一天一次 SQL 聚合，几秒，却把项目从 CRUD 拉到食堂运营 | 可忽略 |
| S5 | 超时消费事务内调支付宝 → 拆出网络 IO | 8 个连接下，0.8s 长事务会占满连接池 | 连接占用下降 |
| S6 | 有取餐号、无叫号 → 叫号 + 大屏 | 复用已有 WebSocket，增量内存≈0 | 几乎为零 |
| S7 | 下单直接扣库存 → 锁定库存三段式 | 待支付订单不该占真实库存；三态让"可用库存"可解释 | +1 列 |
| S8 | 食堂隔离散写各 service → `@DataScope` 声明式切面 | 越权风险；多食堂管理员演示时漏洞会直接暴露 | 0（无新增组件） |
| S9 | 超时时长硬编码 → 配置化 | 改时长要改代码重启；但队列级 TTL 有"改配置不生效"的坑 | 几乎为零 |
| T1 | 无测试 → Mockito + 真实 MySQL | Testcontainers 在 4GB 预算下会压垮；H2 测不准生成列唯一索引 | 单测 <50MB |

**依赖关系**：**S7 应先于 S3 落地**——分桶的前提是「可用库存 = `stock` − `lock_stock`」这个口径已经成立，否则分桶后仍要回补真实库存，等于把问题复制成 10 份。S8、S9 相互独立，随时可插入。

---

## 五、逐条说明

### R1　容器按链路启停

**现状**：`docker-compose.yml` 五个服务（mysql / redis / rabbitmq / backend / frontend）默认全部启动，无任何 `mem_limit` 或 `deploy.resources`。

**改法**：给 compose 加 `profiles`，`mq` 归到秒杀/超时联调用的 profile；`backend`、`frontend` 归 `deploy`，本地开发不用。

```yaml
  rabbitmq:
    image: rabbitmq:3.13-management-alpine
    profiles: ["mq"]
    # 其余不变

  backend:
    profiles: ["deploy"]
  frontend:
    profiles: ["deploy"]
```

```bash
# 日常（点单联调、看页面、改业务代码）
docker compose up -d mysql redis

# 需要秒杀链路 / 超时取消时
docker compose --profile mq up -d

# 一次性全量部署验收
docker compose --profile mq --profile deploy up -d
```

**为什么改这一处**：不是"少起一个容器更省"，而是 RabbitMQ 的**成本结构特殊**——它空载就带一个 Erlang VM（150–250MB），是全套里最贵又最少用的组件。但也不能删：`SeckillOrderConsumer`、`OrderTimeoutConsumer` 的 `@RabbitListener` 在启动时就要求连得上，连不上会反复重连并刷日志，秒杀链路直接不可用。所以正确解是"保留定义、默认不启"。

**开销**：省 200–300MB 常驻。

**验证**：`docker stats --no-stream` 记录三容器总和；`docker compose config --services` 确认未启 profile 的服务不在列表。

---

### R2　容器限额与 WSL 配额校准

**现状**：容器无内存上限；`~/.wslconfig` 的 4GB 是外部配置，容器并不知道。

**改法**：Compose V2 下用 `deploy.resources.limits`（非 swarm 模式也生效）：

```yaml
  mysql:
    deploy:
      resources:
        limits:
          memory: 768m
    command:
      - --character-set-server=utf8mb4
      - --collation-server=utf8mb4_unicode_ci
      - --default-time-zone=+8:00
      - --innodb-buffer-pool-size=256M
      - --performance-schema=OFF
      - --max-connections=100

  redis:
    command: redis-server --appendonly yes --maxmemory 160mb --maxmemory-policy noeviction
    deploy:
      resources:
        limits:
          memory: 160m

  rabbitmq:
    environment:
      RABBITMQ_VM_MEMORY_HIGH_WATERMARK: 0.4
    deploy:
      resources:
        limits:
          memory: 384m
```

**为什么改这一处**：MySQL 是唯一会**随并发膨胀**到上限的容器，也是唯一有大量可关的诊断开销的组件。`performance_schema` 在 8.0 默认开启，常占 100–200MB，而本项目根本不用它；相比之下，压 buffer pool 会直接伤到查询性能。改这一处，是拿"不用的诊断能力"换内存。

**关键细节：Redis 不能设 `allkeys-lru`。** 秒杀库存 key 一旦被淘汰，`seckill.lua` 会返回 `-3`（未预热），用户看到"抢购失败"而库存其实还在；宁可 `noeviction` 下写入报错，也不要静默丢库存。所以这里限的是容量上限，不是淘汰策略。

**开销**：省 300–500MB；容器总预算控制在 2.3GB 以内。

**验证**：`docker stats --no-stream`；`redis-cli info memory | grep maxmemory`；`SHOW VARIABLES LIKE 'performance_schema'` 应为 OFF。

---

### R3　Docker 数据迁到 D 盘

**现状**：Docker Desktop 默认把镜像与卷放在 `C:\Users\<user>\AppData\Local\Docker\wsl`。

**改法**：Docker Desktop → Settings → Resources → Advanced → Disk image location 改为 `D:\docker`，Apply & Restart。迁移期间会重启 WSL，需先 `docker compose down`。

**为什么改这一处**：C 盘 56.8GB 要同时承受 IDE 索引、浏览器缓存、系统更新；而**每次 `docker compose build backend` 都会新增一层镜像**，这是只增不减的项。D 盘 595GB 闲置，迁移是一次性成本。

**开销**：释放 5–15GB（视镜像与日志量）。

**验证**：`docker info | grep "Docker Root Dir"`；迁移前后各记录一次 `Get-PSDrive C` 的 Free 值。

---

### R4　后端运行档位：JVM + Tomcat + Druid

**现状**：
- `application.yml:7-12` 把 Tomcat 调到 `max-threads: 500`、`accept-count: 500`、`max-connections: 8192`，注释写明是"压测用"。
- `application.yml:60` Druid `max-active: 20`。
- 启动方式 `java -jar`，无任何堆参数 → JDK 17 默认最大堆约为物理内存的 1/4（本机约 4GB）。

**改法**：拆 profile，日常与压测分离。

`src/main/resources/application-local.yml`：

```yaml
server:
  tomcat:
    threads:
      max: 100
      min-spare: 10
    accept-count: 200
    max-connections: 2000
spring:
  datasource:
    druid:
      max-active: 8
      min-idle: 2
      initial-size: 2
```

启动：

```bash
java -Xms256m -Xmx512m -XX:MaxMetaspaceSize=256m \
  -jar Order_On_Campus_backend/target/Order_On_Campus_backend-0.0.1-SNAPSHOT.jar \
  --spring.profiles.active=local
```

压测档不新建 profile，直接用默认 `application.yml`（它现在就是 500 线程的压测档位），只把堆给足：

```bash
java -Xms1g -Xmx1g -jar Order_On_Campus_backend/target/Order_On_Campus_backend-0.0.1-SNAPSHOT.jar
```

**为什么改这一处**：500 线程不是"更强的运行配置"，而是**为压测临时调高的档位**，它有三个隐性成本：① 每线程栈默认 1MB，500 线程对应约 500MB 地址空间与部分常驻；② 线程数远超 CPU 数，调度与上下文切换本身就是噪声；③ 配合无上限的默认堆，GC 预留会把可用内存吃掉一半。日常场景（自己点单 + 一个管理页）峰值并发是个位数，100 线程都算宽裕。

同时要明确一条**互斥关系**：`-Xmx512m` 与压测不能同时成立。压测时若只给 512MB，GC 会成为主瓶颈，测出来的是 JVM 而不是 DB 的差异——这正是很多人"加了 Redis 反而没变快"的误判来源。

**Druid 20 → 8**：Tomcat 100 线程、单机 MySQL 的情况下，8 个连接足够；每个 MySQL 连接在容器侧都有固定缓冲，20 个是纯浪费，还会在慢查询时把连接池占满（见 S5）。

**开销**：省 0.6–1GB。

**验证**：`jinfo -flag MaxHeapSize <pid>` 应返回 `536870912`（即 512m）；`jstat -gc <pid> 1s` 看老年代增速；`curl -s localhost:8099/druid/datasource.json` 看 active 连接峰值。

---

### R5　压测方法学

**现状**：`jmeter/seckill-redis.jmx:41` 与 `seckill-db-baseline.jmx:36` 固定 `num_threads=500`；本机未安装 JMeter；README 已自陈 347 req/s 是"下限"。

**改法**：三件事。

1. 用 CLI 模式，堆固定 512MB（GUI 会额外占 300–500MB，且渲染线程干扰测量）：

```bash
jmeter -n -t jmeter/seckill-redis.jmx -Jthreads=200 \
  -l result-redis.jtl -e -o report-redis
```

2. 把线程数参数化，默认值改为 200：

```xml
<stringProp name="ThreadGroup.num_threads">${__P(threads,200)}</stringProp>
```

3. 结论里固定一句偏差声明：**"同机压测，绝对值不可信，相对改善倍数可信"**。

快速摸点可用 `hey`（单二进制、10–30MB，无 GUI）：

```bash
hey -n 5000 -c 200 -m POST \
  -H "Authorization: <token>" -H "Content-Type: application/json" \
  -d @seckill-body.json http://localhost:8099/<秒杀接口路径>
```

**为什么改这一处**：问题不在"并发不够高"，而在**压测端与被压端共享同一颗 CPU**。500 并发时 JMeter、后端、MySQL 三方分 16 线程，任何一方的 GC 都会污染另外两方的响应时间。降到 200 并改 CLI，本质是拿"不可解释的高并发"换"可解释的绝对并发"——面试里"200 并发下把丢更新从 5/5 降到 0/5"比"我压了 500 并发"更难被追问倒。

**开销**：省 400–600MB，且结果方差显著下降。

**验证**：同一脚本连跑两次，比较 `analyze.sh` 输出的 P90 波动；波动超过 20% 说明仍受同机干扰，应进一步降并发或关闭无关进程。

---

### R6　构建链

**现状**：Maven 3.6.1（位于 `D:\IDEA\LangChain\...` 的资料目录）；后端目录有 `.mvn` 但**没有 `mvnw`/`mvnw.cmd`**；前端 `vite build` 无 Node 堆限制。

**改法**：

```bash
# 方案 A：升级到 Maven 3.9.x 并设 MAVEN_HOME
# 方案 B：在 backend 目录生成 wrapper（推荐，随仓库走）
mvn -N wrapper:wrapper -Dmaven=3.9.9
./mvnw -q clean package -DskipTests

# 前端构建限制 Node 堆（git-bash）
export NODE_OPTIONS=--max-old-space-size=1536
npm run build
```

**为什么改这一处**：Maven 3.6.3 是 Spring Boot 3.x 的硬性下限，3.6.1 可能在某些插件解析阶段直接失败——这类错误信息指向依赖而不是版本，排查成本远高于升级成本。Node 堆限制针对的是 8 个 E 核 + 核显下的并行打包峰值，避免 OOM 后误判为"代码问题"。

**开销**：构建峰值从可能 2GB+ 收敛到约 1.5GB。

**验证**：`mvn -v` 确认版本；`npm run build` 后检查 `dist/` 产物文件的 mtime 与体积。

---

### S1　秒杀限流：`Semaphore` → Redis 令牌桶

**现状**：`TSeckillActivityServiceImpl.java:66` 的 `private final Semaphore SECKILL_SEMAPHORE = new Semaphore(300)`，注释已标注"单机限流，面试延伸：令牌桶/Redis 分布式限流"。

**改法**：`seckill/rate_limit.lua` + 一次 `execute` 调用。

```lua
-- KEYS[1] rate:seckill:{activityId}:{userId}
-- ARGV[1] capacity  ARGV[2] refillPerSec  ARGV[3] now(ms)  ARGV[4] ttl(sec)
local b = redis.call('HMGET', KEYS[1], 'tokens', 'ts')
local tokens = tonumber(b[1]) or tonumber(ARGV[1])
local ts = tonumber(b[2]) or tonumber(ARGV[3])
local delta = math.max(0, tonumber(ARGV[3]) - ts) / 1000.0
tokens = math.min(tonumber(ARGV[1]), tokens + delta * tonumber(ARGV[2]))
if tokens < 1 then
  redis.call('HMSET', KEYS[1], 'tokens', tokens, 'ts', ARGV[3])
  redis.call('EXPIRE', KEYS[1], ARGV[4])
  return 0
end
redis.call('HMSET', KEYS[1], 'tokens', tokens - 1, 'ts', ARGV[3])
redis.call('EXPIRE', KEYS[1], ARGV[4])
return 1
```

**为什么改这一处**：单机信号量的问题不是"性能差"，而是**它约束不了扩容后的总量**——起第二个实例，实际放行量就是 300×2。而项目已经在 Redis 上做库存预扣，把限流放到同一层，等于零新增组件、零新增运维。**不用 Redisson**：这里只需要令牌桶，不需要可重入锁/看门狗，多引一个客户端在 4GB 预算下不划算。

**必须配套的行为**：Redis 不可用时秒杀应**快速失败**（返回"活动火爆，请稍后再试"），不能放行——否则限流失效，库存直接被压进 Lua 重试。

**开销**：每请求 +1 次 Redis RTT（本地 <0.2ms），内存 KB 级。

**验证**（这条的验证就是"为什么必须改"的证据）：单实例把 capacity 设为 10，用 50 并发打，拒绝比例应接近 40/50；再起第二个实例（`--server.port=8098`，共用 Redis）重复压测，若总放行仍是 10 说明限流已在共享层；用旧 `Semaphore` 版本对照则会是 20。

---

### S2　巡检多实例化：进程内 Map → Redis Hash

**现状**：`SeckillReconcileTask` 用 `ConcurrentHashMap` 保存上一轮的 R/P/O 与"异常首次出现时间"，`@Scheduled(fixedDelay = RECONCILE_INTERVAL_MS, initialDelay = 20_000)`（常量 `60_000`，见 `SeckillReconcileTask.java:66,122`）每轮自己与自己比。

**改法**：

```
HSET reconcile:snap:{activityId} R <v> P <v> O <v> S <v> TS <ms>   # TTL = 2 × interval
SET  reconcile:flag:{activityId} <firstAnomalyTs> NX EX 86400      # 异常起始时间
```

**为什么改这一处**：巡检的价值在于"看到全局"，而当前设计一旦扩容，两个实例各查各自快照——A 实例看不见 B 实例造成的库存偏差，且两者的判据 B（`P-O>0` 持续 120s）会各自计时，导致同一异常被报两次或被漏报。这是"多实例化"必须先解决的前置项，而且改动只落在 1 个类里，风险可控。

**开销**：每活动每分钟 2 次 Redis 写，可忽略。

**验证**：起两个实例（错开 `initialDelay`），人为制造一次"回补失败"（把 `compensate.lua` 的 INCR 临时跳过），确认只告警一次且两个实例看到同一份快照。

---

### S3　热点库存：单行扣减 → 库存分桶

> **前置依赖**：先做 S7（锁定库存三段式）。分桶要按「可用库存」分配，如果库存口径还是"下单即扣真实库存"，分桶只是把一行热点拆成十行，取消回补依然要靠猜。

**现状**：`TDishMapper.java:22-24` 的 `UPDATE t_dish SET stock = stock - #{quantity} WHERE id = #{dishId} AND stock >= #{quantity}`。语义正确、无超卖，但饭点时全校抢同一批菜，这一行的行锁是唯一热点。

**改法**：

```sql
CREATE TABLE t_dish_stock_bucket (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  dish_id BIGINT NOT NULL,
  bucket_no TINYINT NOT NULL,
  stock INT NOT NULL DEFAULT 0,
  UNIQUE KEY uk_dish_bucket (dish_id, bucket_no)
);
```

扣减按 `bucket = (userId + attempt) % 10` 起步，失败则轮转到下一桶，最多试 3 桶；取消回补回到原桶（在 `t_order_detail` 记 `bucket_no`）；对外 `stock` 走汇总视图。

**为什么改这一处**：这是校园场景**真实**的高并发点——12:00–12:10 全校打同一批菜，而不是"每天限量 100 份特价套餐"。秒杀那条链路是在练习高并发技术，分桶解决的是业务本身的热点。更关键的是：它的效果在单机 200 并发下就能观测到（行锁等待下降、P99 下拉），不需要真实流量来证明。

**代价要说清**：① 菜品列表页的库存查询从单行变成 `SUM(10 行)`，需要一次聚合（或用汇总表异步刷新）；② 一致性从"单行原子"退化为"汇总=明细之和"，必须配一条巡检（可复用 S2 的框架）；③ 桶空但总量有货时会出现"看似售罄"，需要轮转重试兜住。

**开销**：+1 张表、+1 个聚合查询；内存无变化。

**验证**：同一菜品 200 并发下单，对比 `SHOW ENGINE INNODB STATUS` 的 `lock wait` 次数与 P99；再核对 `SUM(stock)` 与历史销量是否守恒。

---

### S4　备餐量预测：从"统计展示"到"可执行建议"

**现状**：`StatsServiceImpl` 有取餐时段分布（`:88` 附近）与热门菜品排行，只用于看板展示，没有产出任何可执行量。

**改法**：每日 03:00 单次任务，两步走——SQL 只做「按天聚合」，分位数放到应用层算。

```sql
-- 第一步：按 (日期, 窗口, 时段, 日类型) 聚合实际出餐量，SQL 保持可执行
SELECT DATE(o.create_time) AS biz_date,
       d.window_id,
       o.pickup_time_slot,
       CASE WHEN WEEKDAY(o.create_time) < 5 THEN 'WEEKDAY' ELSE 'WEEKEND' END AS day_type,
       SUM(od.quantity) AS qty
FROM t_order o
JOIN t_order_detail od ON od.order_id = o.id
JOIN t_dish d ON d.id = od.dish_id
WHERE o.status IN (2, 3)                         -- 只统计真正出餐/取餐的订单
  AND o.create_time >= CURDATE() - INTERVAL 28 DAY
GROUP BY biz_date, d.window_id, o.pickup_time_slot, day_type;
```

第二步在 Java 里按 `(window_id, time_slot, day_type)` 分组成 `qty` 序列，排序取 p50/p90，写入 `t_prep_suggestion(biz_date, window_id, time_slot, day_type, p50, p90, samples)`。

规则：建议量取 p90（宁可略多）；`samples < 8` 时只写样本数、不给建议——按 28 天窗口，工作日序列最多 20 个样本、周末最多 8 个，阈值正好卡在"周末刚够、再少就不能当规律"的位置。

**为什么改这一处**：这是**成本最低、收益最不像 CRUD** 的一处。一天一次聚合、几秒 CPU，却把项目从"点餐系统"推到"食堂运营"——面试里唯一能讲业务理解的入口。**不做模型**：核显没有 CUDA、也不该为此常驻 Python 服务；分位数对 ≤28 个样本排序取分位即可，比 SQL 窗口函数更好读、更好验证（"为什么建议 87 份"能答得出）。

同时这也回答了一个必然会被问到的问题：**为什么按 weekday/weekend 分开而不是按"同星期几"**——"同星期几"在 28 天里只有 4 个样本，样本太少，任何分位数都不可信；分两类后工作日 20 个、周末 8 个，才够支撑一个建议值。

**开销**：可忽略（每天一次，单次 <1s）。

**验证**：手工灌 28 天历史数据，跑任务，与手算的 p50/p90 对照；再造一组 `samples=5` 的窗口，确认不出建议。

---

### S5　超时消费者事务瘦身

**现状**：`OrderTimeoutConsumer.java:57` 方法级 `@Transactional`，方法体内调用支付宝 `tradeQuery`（注释自陈约 0.8s），整个网络往返期间持有 Druid 连接与事务。

**改法**：拆成两段——先用无事务的只读查询拿到订单与支付状态，网络调用放在事务外；确认未支付后，再开一个短事务做「条件删除 + 回补库存 + 秒杀单已售 -1」。

**为什么改这一处**：R4 把 Druid 降到 8 连接后，这个问题的严重性反而上升——一条 0.8s 的长事务在饭点消息堆积时，8 条并发就足以占满连接池，表现为"整个系统忽然卡住"。`@Transactional` 包着 HTTP 调用是典型的连接持有放大器，也是"事务里不要放远程调用"这条原则的具体落地。

**开销**：连接持有时间从 ~800ms 降到 ~20ms。

**验证**：一次塞 50 条超时消息，观察 `druid/datasource.json` 的 active 峰值；改前会顶到 8，改后应在 2–3 波动。

---

### S6　取餐叫号与大屏

**现状**：取餐号 `A001` 已生成（`Redis INCR`），状态变更通过 `OrderWebSocketHandler` 推给本人与管理员，但没有"叫号"这个显式动作，也没有窗口大屏。

**改法**：新增 `t_call_record(order_id, pickup_no, window_id, called_at)`；管理员点"叫号"→ 落库 + WS 广播 `CALL` 事件；大屏页仅订阅 WS，不轮询。

**为什么改这一处**：零新增中间件（复用已有 WS 通道），增量内存几乎为 0，但补上了校园食堂最刚需的一环——窗口喊号。更重要的是它给"选取餐时段"补上闭环：没有叫号，时段只是一个写入数据库的字段。

**开销**：几乎为零（WS 会话数少量增加）。

**验证**：两个浏览器分别开大屏与用户页，管理员点叫号，两端应同时收到；断开一端重连后不丢后续事件。

**延伸（形态参考，不单列一条）：扫码核销**。现在是管理员在列表里找订单点"确认取餐"，真实食堂是窗口扫码。改法：取餐码生成二维码（前端 `qrcode` 库），窗口端扫码调 `POST /orders/{pickupNo}/verify`，服务端一行条件更新 `UPDATE t_order SET status = 3 WHERE pickup_no = ? AND status = 2`——重复扫码第二次影响 0 行，幂等天然成立。代价：1 个接口 + 前端二维码展示，无新增中间件。来源：三勾点餐（jjjfood）的"核销订单"形态，只借交互，不借实现。

---

### S7　库存三态：下单即扣 → 锁定库存

**现状**：`TDishMapper.java:22-24` 下单直接 `stock = stock - ?`；取消与超时靠 `restoreStock` 回补（`TOrderServiceImpl.java:951`、`OrderTimeoutConsumer.java:126`）。待支付订单占的是**真实库存**——15 分钟待付窗口里，别人看到的是"售罄"。

**改法**：`t_dish` 加 `lock_stock INT NOT NULL DEFAULT 0`，三个动作各一条原子 SQL：

```sql
-- 下单：只锁不扣
UPDATE t_dish SET lock_stock = lock_stock + #{qty}
 WHERE id = #{dishId} AND stock - lock_stock >= #{qty};

-- 支付成功：锁转实扣
UPDATE t_dish SET stock = stock - #{qty}, lock_stock = lock_stock - #{qty}
 WHERE id = #{dishId};

-- 取消 / 超时：只释放锁
UPDATE t_dish SET lock_stock = lock_stock - #{qty} WHERE id = #{dishId};
```

对外口径：**可用库存 = `stock` − `lock_stock`**。

**为什么改这一处**：这是"回补"这个动作的根。现在取消要走 `restoreStock`，回补失败就是丢更新——项目已经为此修过一次（读改写改原子 SQL），但只要方向还是"先扣再补"，这类不一致就一直有。三态之后，取消不再需要"加回真实库存"，只是释放锁，失败面小得多；待支付订单也不再吃掉别人的可售库存。

顺带修一处：`TSeckillActivityServiceImpl.java:267-270` 的配额校验现在比较 `dish.getStock()`，应改为比较可用库存，否则锁了一堆待付订单时仍允许创建超额秒杀活动。

**一个必须自己改的地方**：mall 的 `lockStock()` 是"先查再改"（`selectByPrimaryKey` → `setLockStock` → `update`），高并发下本身会丢更新。照抄要把第二步换成上面那条带 `WHERE stock - lock_stock >= ?` 的条件更新，让 DB 判余量，而不是应用层判。

**开销**：+1 列；改下单 / 支付回调 / 取消三处；巡检口径加一项 `lock`。

**验证**：200 并发下单，其中一部分支付、一部分取消，结束后核对 `stock + lock_stock` = 初始库存 − 已支付销量；再故意让回补失败一次，确认差异只体现在 `lock_stock` 上而不是真实库存。

**参考来源**：mall `OmsPortalOrderServiceImpl.java` 的 `lockStock` / `paySuccess` / `cancelTimeOutOrder` 三段式；原子写法是本项目自己补的。

---

### S8　食堂级数据权限：散写过滤 → 声明式切面

**现状**：食堂隔离散在各 service 手写——`TOrderServiceImpl.java:740-788` 的 `winWrapper.eq(TWindow::getCanteenId, canteenId)`，`StatsServiceImpl`、`TDishServiceImpl` 各有自己一套；`canteenId` 由请求参数传入。

**改法**：`@DataScope(canteenAlias = "w")` + 一个切面：从 Sa-Token 登录态取角色 → 系统管理员不加条件，食堂管理员取自己的 `canteen_id` 集合 → 存入 `DataScopeContext`（ThreadLocal）→ service 统一 `wrapper.in(TWindow::getCanteenId, DataScopeContext.get())`。

**为什么不能照抄若依**：若依把 `AND (dept_id IN (...))` 拼成字符串塞进 XML 的 `${params.dataScope}`，而本项目用 LambdaQueryWrapper——拼字符串等于自己开一个注入口，还会绕过 wrapper 的类型检查。改成"切面产出 ID 集合 + `wrapper.in()`"，声明式的形式留下了，SQL 拼接的风险没有引进来。

**为什么值得改**：这是当前唯一能被"演示出来"的安全缺口——用 `A00001`（食堂 2 管理员）登录，把请求参数里的 `canteenId` 改成 1，就能看到食堂 1 的订单。README 里专门准备了三个食堂管理员来演示隔离，这个洞一旦被发现，前面所有精心设计都会被折扣。

**开销**：0 新增组件；1 个注解 + 1 个切面 + 改 3–4 处查询。

**验证**：`A00001` 登录后构造 `canteenId=1` 的请求，订单列表与统计应返回空或 403；换 `1021`（系统管理员）同一请求应看到全部；再确认学生端不受影响。

**参考来源**：RuoYi `DataScopeAspect.java` 的"注解 + AOP + 五种数据范围"分层思路；落地方式按 wrapper 改写。

---

### S9　超时时长配置化

**现状**：`RabbitMQConfig.java:91` 的 `args.put("x-message-ttl", 900000)`，15 分钟写死在队列声明里，改时长要改代码重启。

**改法**：读外部配置 `order.pay-timeout-minutes`，换算毫秒后作为队列参数。

**这条必须写清一个坑**：`x-message-ttl` 是**队列属性**，队列已存在时 broker 会忽略新声明（`RabbitMQConfig.java:84` 的注释已写明这一点）。所以"改配置即生效"在这里不成立，两种落地方式各有代价：

| 方式 | 代价 |
|---|---|
| 配置化 + 删队列重建（`rabbitmqctl delete_queue` 或管理台删） | 演示改时长不用重编译，但需要一次手工运维动作，且重建期间消息不可用 |
| 改用消息级 TTL（发消息时设 `expiration`） | 不用重建队列，但会有队头阻塞——前一条 TTL 长的消息会挡住后面短 TTL 的 |

**为什么还是值得做**：至少把时长从代码常量变成外部配置，演示时改 5 分钟不用重新打包；更重要的是这条能讲清"为什么 mall 改配置文件就生效、我这里不行"——mall 的延迟靠 RocketMQ 消息级延迟，本项目靠队列级 TTL，机制不同，照抄会得到一个"改了配置没反应"的坑。

**开销**：几乎为零（+1 配置项 + 1 次读取）。

**验证**：配置改 5 → 删队列重建 → 下单应在 5 分钟被取消；不重建队列再试一次，确认仍按 15 分钟走（先证明坑真实存在，再谈解决）。

**参考来源**：mall `oms_order_setting.normal_order_overtime` 的配置化思路；落地方式因 TTL 机制不同而改写。

---

### T1　测试策略：Mockito + 真实 MySQL，不用 Testcontainers

**现状**：`Order_On_Campus_backend/src` 下**没有 `test` 目录**，全部结论依赖真实链路 + 压测 + A/B 对照。

**改法**：

- 纯逻辑用 Mockito 单测：秒杀脚本的三种返回（-1/-2/-3）、`compensate` 幂等分支、支付金额校验、状态机非法流转。
- DB 行为（生成列唯一索引、`WHERE stock >= ?` 原子扣减）用**真实 MySQL 容器**做集成测试，复用已在跑的 `ooc-mysql`。
- 明确不用 Testcontainers。

**为什么不用 Testcontainers**：每跑一次测试要再起一个 MySQL 容器（500MB 内存 + 十几秒启动），在 4GB WSL 预算下会把整个环境压垮；而 H2 对 MySQL 的 `GENERATED ALWAYS AS ... VIRTUAL` 与 `IFNULL` 语义支持有差异——最该被测的"取消后可重抢"这条唯一索引逻辑，恰好是 H2 测不准的地方。拆成"纯逻辑 Mockito + DB 行为真实库"是低配下唯一可行的组合。

**开销**：Mockito 单测 <50MB；集成测试复用现有容器，0 增量。

**验证**：`mvn test` 全绿；故意把 `seckill.lua` 的 `DECR` 改成 `INCR`，确认单测变红（证明测试有效而非空跑）。

---

## 六、落地顺序

**P0（半天，只动配置，不改一行 Java）**

1. R1 compose profiles + R2 容器限额
2. R3 Docker 数据迁 D 盘
3. R4 `application-local.yml` + 启动参数
4. R5 压测改 CLI、线程降 200

验收：`docker stats` 三容器总和 < 2.4GB；完整走通"下单 → 支付 → 制作 → 取餐"；一次 jtl 归档落在 `jmeter/report-*`。

**P1（1–2 天，每条只改一个类或加一个文件）**

5. S5 事务瘦身（改 1 个方法）
6. S2 巡检 Redis 化（改 1 个类）
7. S1 Redis 令牌桶（+1 个 lua、+1 个方法）
8. S9 超时时长配置化（+1 配置项，最小改动，先做掉）
9. S8 数据权限切面（1 注解 + 1 切面 + 3–4 处查询，安全缺口优先于功能）
10. T1 Mockito 单测起步（先覆盖秒杀返回值与补偿幂等）

**P2（选做，按面试方向挑 1–2 个，不要全做）**

11. S7 库存三态（+1 列 + 3 处改动）——**S3 的前置**，也是"回补"这条线的最优解
12. S3 库存分桶——工作量最大，最能讲"业务理解 + 并发权衡"（必须先完成 S7）
13. S4 备餐预测——最轻，最像业务
14. S6 叫号大屏 + 扫码核销——演示效果最好

选型建议：只做一件事选 **S7**（它把库存口径讲清楚，且能对上已经修过的丢更新）；只想讲安全选 **S8**；只想演示好看选 **S6**。

---

## 七、明确不做（附理由）

| 不做 | 理由 |
|---|---|
| 微服务拆分 / K8s / Service Mesh | 4GB WSL 下起 5 个 Java 进程不现实，且个人项目拆了也讲不出治理能力 |
| Elasticsearch | 单容器起步 1GB+，本项目菜品量级前端过滤够用 |
| Redis 集群 / 哨兵 | 单机无法验证故障转移，"配了但从没切过"是负资产 |
| Testcontainers | 见 T1：内存与 H2 兼容性双重不成立 |
| 1000+ 并发压测 | 同机测不出，且会触发轻薄本降频，数据反而不如 200 并发可信 |
| Spring Security 替换 Sa-Token | 迁移成本大、收益仅在话术层面，与硬件无关的改动静止在此 |
| 前端从 static 拆成常驻 Nginx | 本地多一个进程、零收益；容器部署路径 `deploy/` 已存在，需要时再用 |
| 接单自动打印小票（云打印） | 需要云打印机硬件 + 第三方设备账号，本机无法验证；同类的"后厨出单"只借形态，不引设备 |

---

## 八、改动与面试追问的对应

| 改动 | 大概率被追问 | 答法要点 |
|---|---|---|
| R4 500→100 线程 | "为什么降线程数" | 线程数是压测档位不是运行档位；每线程 1MB 栈 + 调度开销；日常并发个位数 |
| R5 200 并发 | "为什么不压更高" | 同机压测的三方干扰；200 并发下结论可解释、可复现 |
| S1 Redis 令牌桶 | "为什么不直接 Redisson" | 只要令牌桶不要可重入锁；多一个客户端在 4GB 预算下不划算 |
| S2 巡检 Redis 化 | "为什么要多实例" | 不是为了扩容，而是为了证明判据不依赖进程内状态 |
| S3 分桶 | "桶空但总量有货怎么办" | 轮转重试 3 桶；汇总与明细之和做巡检；极端情况回落到单行 |
| S4 备餐预测 | "为什么不用模型" | 无 GPU、无常驻 Python；分位数可解释、可手算验证 |
| S5 事务瘦身 | "为什么网络调用不能进事务" | 连接持有时间从 800ms 到 20ms；8 连接下 8 条并发即可打满 |
| S7 库存三态 | "为什么不直接扣库存" | 待支付订单不该占真实库存；三态让可用库存 = stock − lock 可解释；取消只释放不回补，失败面更小 |
| S7 库存三态 | "mall 那个实现能直接用吗" | 不能，它是先查再改；我改成带 `WHERE stock - lock_stock >= ?` 的条件更新，让 DB 判余量 |
| S8 数据权限 | "你怎么保证食堂管理员看不到别家" | 注解 + 切面产出 ID 集合 + `wrapper.in()`；现场演示 `A00001` 改参数查食堂 1 被拦 |
| S9 时长配置化 | "改了配置为什么没生效" | 队列级 TTL 是队列属性，broker 忽略新声明；要么删队列重建，要么改消息级 TTL 并接受队头阻塞 |
| T1 不用 Testcontainers | "测试怎么保证隔离" | 纯逻辑 Mockito 隔离；DB 行为用真实库并按表清理，隔离靠"每测一清" |

---

## 九、事实边界

- 硬件数值为 2026-11-19 21:40 实测，内存与磁盘随使用浮动；WMI 把板载内存报成 8×2GB DIMM 属常见误报，物理总量按 15.7GB 计。
- 各组件内存与收益均为**量级估算**（依据镜像常规占用与 JVM 默认行为），未在本机逐项压测；`docker stats` 的实测值应替换本文的估算值。
- JMeter 未安装，本文的 CLI 命令按官方形态给出，**未在本机执行**；`-Jthreads=200` 需要先按 R5 把 `.jmx` 里的 `num_threads` 改为 `${__P(threads,200)}` 才生效。
- 代码引用行号基于当前工作区版本（`91d3df4`），改动后会漂移，定位以类名/方法名为准。
- S3 与 S4 涉及新增表与聚合查询，本文给出的是改造方向与验收口径，未包含完整 DDL 与迁移脚本。
- S7、S8、S9 的外部参考实现我只读了源码与 README，**没有在本机跑过那两个项目**；"参考来源"指的是设计思路的来源，不代表本项目已验证同等效果。

---

## 十、外部参考来源（可核验）

全文 16 条（R1–R6、S1–S9、T1）里，只有三条有明确的开源项目出处，其余为自拟或官方文档。这一节专门把出处与"是否照抄"标清楚，避免面试时把通用模式说成某项目独创。

| 本文条目 | 参考来源（可核验） | 借鉴了什么 | 是否照抄 |
|---|---|---|---|
| S7 库存三态 | mall `OmsPortalOrderServiceImpl.java`（`lockStock` / `paySuccess` / `cancelTimeOutOrder`） | 三段式：下单锁、支付转扣、取消释放 | 否。它是"先查再改"，本文改成 `WHERE stock - lock_stock >= ?` 的条件更新 |
| S8 数据权限 | RuoYi `DataScopeAspect.java` + `@DataScope` 注解 | 注解 + AOP + 五种数据范围的声明式分层 | 否。它把 SQL 片段塞进 XML `${params.dataScope}`，本文改为切面产出 ID 集合 + `wrapper.in()` |
| S9 时长配置化 | mall `oms_order_setting.normal_order_overtime` | 把超时时长从代码搬进配置 | 否。它靠 RocketMQ 消息级延迟，本项目是队列级 TTL，需重建队列，机制不同 |
| S6 延伸（扫码核销） | 三勾点餐 jjjfood 的"核销订单"功能 | 交互形态：窗口扫码核销取餐码 | 仅形态，实现是一条条件更新（幂等天然成立） |

不构成参考的（按上一轮调研结论，明确不引入）：

| 项目 | 有但不用 | 原因 |
|---|---|---|
| fuintCatering | 云打印小票、会员卡券积分储值、短信营销 | 需硬件/多商户/营销体系，校园单食堂不成立 |
| yshop-drink | SaaS 多租户、抖音核销、同城配送、骑手接单 | 同上；单校不需要租户隔离与配送网络 |
| litemall | 售后 / 退款流程 | 未能核验到源码；已支付退款要走支付宝退款接口 + 线下确认，收益低于 S7 |
| 黑马点评 | Redisson 分布式锁 | 本项目用 Lua 已覆盖超卖与一人一单，多引客户端在 4GB 预算下不划算 |

**一条给自己的提醒**：S7/S8/S9 讲的都是"参考 + 改写"，面试时正确的说法是"这三处分别受 mall、RuoYi 的某种做法启发，但落地按本项目约束改了"，而不是"我抄了 mall 的实现"。前者能接住追问，后者一问细节就露底。