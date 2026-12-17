# 演示手册（prepare → 验收 → restore）

## 0. 两条命令

```bash
# 开演前：灌 14 天演示订单，并自动重算评分
bash scripts/demo-orders.sh prepare

# 演完：删除全部 DEMO- 订单，重算评分并重建榜单
bash scripts/demo-orders.sh restore
```

> 只操作 `order_no LIKE 'DEMO-%'` 的订单，真实订单不动。
> 后端未启动时脚本会提示跳过 API 调用，可到 `/system/ops` 手动点「重算 / 重建」。

## 前端链接

| 页面 | 链接 | 用途 |
|---|---|---|
| 学生首页 | http://localhost:8099/ | 食堂分数徽标 |
| 学生登录 | http://localhost:8099/login | `2024000 / 123456` |
| 档口页 / 信任卡 | http://localhost:8099/canteen/1 | 分数、准时率、许可证、投诉 |
| 订单详情 / 投诉 | http://localhost:8099/orders/40 | 「投诉本单」入口 |
| 本周榜单 | http://localhost:8099/rankings | 全站榜 / 各食堂榜 |
| 管理登录 | http://localhost:8099/admin-login | 商户 / 平台账号 |
| 商户投诉工单 | http://localhost:8099/admin/complaints | 处理质量/服务类；食安会 403 |
| 商户备餐建议 | http://localhost:8099/admin/prep | p50 / p90 / 建议 |
| 平台投诉工单 | http://localhost:8099/system/complaints | 食安判定 |
| 平台备餐建议 | http://localhost:8099/system/prep | 任意窗口 |
| 平台运维 | http://localhost:8099/system/ops | 重算今日评分 / 重建本周榜单 |

## 账号

| 角色 | 账号 | 密码 |
|---|---|---|
| 学生 | `2024000` | `123456` |
| 第一食堂商户 | `1020` | `admin123` |
| 系统管理员 | `1021` | `admin123` |

---

## 1. 先看空状态

- 打开 http://localhost:8099/canteen/1 → 点「信任卡」：准时率显示 **暂无数据**；
- 打开 http://localhost:8099/admin/prep（`1020 / admin123`）→ 选窗口 1、今天 → 生成：
  显示 **样本不足 0 天**。

一句话：「链路是通的，但库里订单都在 28/30 天窗口外，所以现在是空的。」

## 2. prepare：灌演示数据

```bash
bash scripts/demo-orders.sh prepare
```

预期关键输出：

```
demo_orders  demo_days  demo_amount
28           14         32625.00
...
[2/2] 触发评分重算...
✅ 评分快照已重算
完成。演示订单数：28
```

做了三件事：
1. 灌 14 天 × 2 单 = 28 单，`order_no` 全部以 `DEMO-` 开头；
2. 日期取「今天前 15 天 ~ 前 2 天」，始终落在窗口内；
3. 自动调 `/windows/scores/recalc`，把准时率写进评分快照。

## 3. 验收：看三个数

### 页面验收

- 刷新 http://localhost:8099/canteen/1 → 信任卡：
  - **准时率 92.9%**（26/28，2 单晚到 15 分钟）
  - 近 30 天成立投诉 1（真实投诉 id=6）
  - 许可证正常
- 刷新 http://localhost:8099/admin/prep → 窗口 1、今天 → 生成：
  - **样本 14 天、p50=150、p90=210、建议备 210 份**

### 终端复核

```bash
# ① 订单样本：应 28 单 / 14 天
docker exec ooc-mysql mysql -uroot -proot order_on_campus -e "
SELECT COUNT(*) demo_orders, COUNT(DISTINCT DATE(create_time)) demo_days
FROM t_order WHERE order_no LIKE 'DEMO-%';"

# ② 准时率：应 0.929
docker exec ooc-mysql mysql -uroot -proot order_on_campus -e "
SELECT ontime_rate FROM t_merchant_score WHERE window_id=1;"

# ③ 备餐接口：应 samples=14 / p50=150 / p90=210
TOKEN=$(curl -s -X POST http://localhost:8099/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"userId":"1021","password":"admin123"}' \
  | python -c "import sys,json;print(json.load(sys.stdin)['token'])")
curl -s "http://localhost:8099/api/v1/prep/suggestion?windowId=1&date=$(date +%F)" \
  -H "Authorization: $TOKEN"
```

## 4. 正式功能演示（可选）

1. 学生 `2024000` 登录 → http://localhost:8099/orders/40 → 「投诉本单」；
   类型选 **食品安全**，内容加 `DEMO-` 前缀（方便演完清理）；
2. 商户 `1020` 登录 → 投诉工单 → 处理食安：预期 **HTTP 200 + 业务码 403**，不会掉登录；
3. 平台 `1021` 登录 → 投诉工单 → 把食安处理为 **成立**；
4. 平台运维 → **重算今日评分** → **重建本周榜单**；
5. 回档口页：窗口 1 分数 **3.24 → 2.71**（现有质量投诉 0.2 + 食安 0.7 = 0.9）；
6. `/rankings`：窗口 1 名次下降。

## 5. restore：还原

```bash
bash scripts/demo-orders.sh restore
```

预期关键输出：

```
remaining_demo_orders
0
remaining_demo_details
0
✅ 评分快照已重算
✅ 榜单已重建
完成。演示订单数：0
```

再刷新：
- 信任卡准时率回到 **暂无数据**；
- 备餐页 **样本不足 0 天**；
- 订单总数回到 **40**；
- 窗口 1 分数回到 **3.24**（真实投诉 id=6 仍在）。

## 6. 注意

1. **restore 不删投诉**。演示中提交的投诉如果内容加了 `DEMO-` 前缀，演完执行：
   ```bash
   docker exec ooc-mysql mysql -uroot -proot order_on_campus -e "DELETE FROM t_complaint WHERE content LIKE 'DEMO-%';"
   ```
   然后再跑一次 `bash scripts/demo-orders.sh restore`（或到 `/system/ops` 重算）。
2. 当前基线是 **3.24**（真实投诉 id=6），不是文档里的 3.39；还原后回到 3.24 是正确结果。
3. 演示订单不是真实订单，勿用于统计或对外宣称。