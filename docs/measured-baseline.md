# 三项确定性实测基线（T2）

> 执行时间：2026-12-17 13:35–13:40（CST）
> 执行环境：本机 16GB 轻薄本；后端 `java -Xms256m -Xmx512m -jar Order_On_Campus_backend-0.0.1-SNAPSHOT.jar`（压测档：Tomcat 500 线程 / Druid 20，**不带** local profile）在宿主运行；mysql / redis / rabbitmq 在 Docker（T1 限额 768m / 128m / 256m）。
> 压测口径：同一台机器上 JMeter（200 线程，HEAP 512m）、后端、MySQL 共享同一颗 CPU，**P99 只作参考、不作结论**。
> 脚本：`jmeter/seckill-db-baseline.jmx`（优化前：直连 DB 普通下单，菜品 19 / 窗口 5 / 库存 50）vs `jmeter/seckill-redis.jmx`（优化后：Redis Lua + MQ，活动 8 / 配额 50）；两轮均 `-Jthreads=200`。

## 0. 复跑命令

```bash
# 优化前（DB 直连）
bash jmeter/reset-baseline.sh
cd jmeter && HEAP="-Xms256m -Xmx512m" \
  "D:/IDEA/LangChain/apache-jmeter-5.6.3/bin/jmeter" -n \
  -t seckill-db-baseline.jmx -Jthreads=200 -l result-baseline-200-t2.jtl -e -o report-baseline-200-t2

# 优化后（Redis Lua + MQ）
bash jmeter/reset-seckill.sh          # 等 30 秒定时任务预热，或调 preheat 接口
cd jmeter && HEAP="-Xms256m -Xmx512m" \
  "D:/IDEA/LangChain/apache-jmeter-5.6.3/bin/jmeter" -n \
  -t seckill-redis.jmx -Jthreads=200 -l result-redis-200-t2.jtl -e -o report-redis-200-t2
```

## 1. 容器内存

采样方式：每 5 秒一次、共 24 次（约 120 秒），覆盖整个压测窗口。原始数据：
`docs/eval-mem-t2-baseline.csv`、`docs/eval-mem-t2-redis.csv`。

| 项 | 优化前（DB 直连） | 优化后（Redis） |
|---|---|---|
| MySQL 峰值 | 413.8 MiB | 414.6 MiB |
| Redis 峰值 | 6.24 MiB | 6.55 MiB |
| RabbitMQ 峰值 | 126.8 MiB | 127.9 MiB |
| **三容器同一采样点合计峰值** | **546.4 MiB** | **548.6 MiB** |
| 三容器限额合计 | 1152 MiB | 1152 MiB |

- **改前**（T1 之前）：5 个服务全部在容器里、无任何内存上限；方案原文估算 MySQL 在并发下可独自涨到 800MB+（**未实测**——本轮没有复现「无限额 + 五服务全起」的状态）。
- **改后**（T1 之后，本轮实测）：日常档只起 3 个基础设施容器，实测峰值 **≈ 0.55GB**，比 2.4GB 验收线低约 1.85GB。
- 备注：两种秒杀链路对容器内存影响很小（峰值差 2.2MiB），这组数字验证的是 T1 的分档与限额，不是两种实现的差异。

## 2. 行锁等待

命令（压测前、压测后各取一次，差值即本轮新增）：

```bash
docker exec ooc-mysql mysql -uroot -proot -N -e \
  "SHOW GLOBAL STATUS LIKE 'Innodb_row_lock_waits'; SHOW GLOBAL STATUS LIKE 'Innodb_row_lock_time';"
```

| 轮次 | 压测前（waits / time） | 压测后（waits / time） | 新增等待 | 新增累计等待 |
|---|---|---|---|---|
| 优化前 DB 直连（13:35:33 → 13:36:10） | 0 / 0 ms | 199 / 29309 ms | **199** | **29.3 s** |
| 优化后 Redis（13:38:02 → 13:38:15） | 199 / 29309 ms | 199 / 29309 ms | **0** | **0 s** |

## 3. 丢更新 / 守恒

### 优化前（DB 直连）

13:35:33 用 `bash jmeter/reset-baseline.sh` 重置：dish 19 库存 50 / 销量 0。压测后（13:36:10）：

| 检查项 | 结果 |
|---|---|
| `t_dish` stock / sales | 0 / 50 |
| 守恒式 stock + sales | **50 = 初始 50** ✅ |
| 成功订单数 / 明细行数 / quantity 合计 | 50 / 50 / 50 ✅ |
| 结论 | 200 并发抢 50 份，**丢更新 0**；其余 150 个请求为库存不足（HTTP 层仍 200，业务码在响应体里） |

### 优化后（Redis）

13:37:2x 用 `bash jmeter/reset-seckill.sh` 重置：活动 8 配额 50 / sold=0，dish 19 库存 300（sales 保持 50）；预热后 Redis key=50。压测后（13:38:15）：

| 检查项 | 结果 |
|---|---|
| 活动 sold / 秒杀订单数 / 明细 quantity 合计 | 50 / 50 / 50 ✅ |
| `t_dish` stock / sales | 250 / 100（初始 300 / 50） |
| 守恒式 stock + sales | **350 = 300 + 50** ✅ |
| Redis `seckill:stock:8` / 用户占位 key | 0 / 50 ✅ |
| 结论 | **丢更新 0 / 超卖 0** |

## 4. 参考数据（同机干扰，仅供参考，不作结论）

| 指标 | 优化前 DB 直连 | 优化后 Redis | 比值 |
|---|---|---|---|
| p50 | 1501 ms | 209 ms | 7.2× |
| p90 | 1724 ms | 267 ms | 6.5× |
| p99 | 1790 ms | 298 ms | 6.0× |
| 下单 / 秒杀相位吞吐 | 111.2 req/s | 649.4 req/s | 5.8× |

> 分位数来自 `jmeter/analyze.sh` 同口径重算（原始 JTL：`jmeter/result-baseline-200-t2.jtl`、`jmeter/result-redis-200-t2.jtl`）。优化后的秒杀接口只做「Lua 扣减 + 发 MQ」，订单落库异步完成，两边的「响应时间」不同义，比值只说明量级，不作为结论。
> 与 2026-11-20 的 200 并发记录（约 6.2–6.8×、858/1000 req/s）口径相同但不完全可复现，差异来自同机负载波动；引用时以当次原始 JTL 为准。