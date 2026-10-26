# API 接口设计

## 一、通用规范

### 1.1 接口地址

- **开发环境**：`http://localhost:8099`
- **生产环境**：通过 Nginx 反向代理或 Docker 部署

### 1.2 统一前缀

```
/api/v1
```

### 1.3 请求格式

- GET/POST/PUT/DELETE/PATCH 标准 HTTP 方法
- 请求体统一使用 `application/json`
- 文件上传使用 `multipart/form-data`

### 1.4 响应格式（SaResult）

```json
{
    "code": 200,
    "msg": "操作成功",
    "data": {},
    "token": "...",
    "role": "student"
}
```

- `code`: 200 成功，其他值表示失败
- `msg`: 提示信息
- `data`: 业务数据
- `token` / `role`: 登录接口额外返回

### 1.5 状态码

| code | 说明 |
|------|------|
| 200 | 操作成功 |
| 201 | 创建成功 |
| 400 | 参数错误 |
| 401 | 未认证或 Token 过期 |
| 403 | 无权限 |
| 404 | 资源不存在 |
| 500 | 服务器错误 |

### 1.6 认证方式

所有需要认证的接口在请求头中携带 Token（**不带 Bearer 前缀**）：

```
Authorization: <sa-token-value>
```

## 二、认证模块 `/api/v1/auth`

### 2.1 注册

```
POST /api/v1/auth/register

请求参数: { "userId": "2024001", "password": "123456", "realName": "张三", "phone": "...", "email": "..." }

响应: { "code": 200, "msg": "注册成功", "data": { "realName": "...", ... }, "token": "...", "role": "student" }
```

### 2.2 登录

```
POST /api/v1/auth/login

请求参数: { "userId": "2024001", "password": "123456" }

响应: { "code": 200, "msg": "登录成功", "token": "...", "role": "student", "data": { "realName": "...", ... } }
```

登录返回额外字段（管理员）：`managedCanteenId`, `managedCanteenName`, `managedWindows`

### 2.3 登出

```
POST /api/v1/auth/logout
Headers: Authorization: <token>

响应: { "code": 200, "msg": "登出成功" }
```

### 2.4 获取当前用户信息

```
GET /api/v1/auth/me
Headers: Authorization: <token>

响应: { "code": 200, "data": { "userId": "...", "realName": "张三", "phone": "...", "email": "...", "role": "student", "avatar": "..." } }
```

### 2.5 更新个人信息

```
PUT /api/v1/auth/users
Headers: Authorization: <token>

请求参数: { "username": "...", "realName": "...", "phone": "...", "email": "...", "avatar": "..." }
```

> 路径里**没有 `{id}`**：后端从 Token 取当前登录用户 ID，只能改自己。
> 传进来的 `role` / `password` 会被忽略——避免出现「改一下个人资料顺便把自己提成管理员」。

### 2.6 修改密码

```
PUT /api/v1/auth/users/password
Headers: Authorization: <token>

请求参数: { "oldPassword": "...", "newPassword": "..." }
```

### 2.7 账号列表（公开）

```
GET /api/v1/auth/accounts?role=student
```

返回已注册账号的 `userId` / `username` / `realName` / `role`，供登录页与忘记密码页的下拉选择。
不传 `role` 返回全部。

### 2.8 管理员账号列表（公开）

```
GET /api/v1/auth/admin-accounts
```

只返回 `canteen_admin` / `system_admin`，供管理员登录页下拉选择。

> 2.7 / 2.8 都**不需要登录**——登录页还没拿到 Token，拿不到就填不了账号。
> 代价是账号名（学号/工号）与真实姓名对外可见，这是本项目为演示便利做的取舍，
> 公网部署前应当关掉或加限流。

### 2.9 忘记密码（公开）

```
POST /api/v1/auth/forgot-password

请求参数: { "userId": "...", "realName": "...", "newPassword": "..." }
```

靠「学号/工号 + 真实姓名」两个都对上才允许重置。

## 三、用户管理模块 `/api/v1/users`

### 3.1 用户列表

```
GET /api/v1/users?role=&page=1&size=10
Headers: Authorization: <token> (system_admin)
```

### 3.2 用户详情

```
GET /api/v1/users/{id}
```

### 3.3 创建用户

```
POST /api/v1/users
请求参数: { "userId": "...", "username": "...", "password": "...", "realName": "...", "role": "canteen_admin" }
```

### 3.4 更新用户

```
PUT /api/v1/users/{id}
```

### 3.5 删除用户

```
DELETE /api/v1/users/{id}
```

### 3.6 修改用户状态

```
PATCH /api/v1/users/{id}/status
请求参数(body): 1(启用) 或 0(禁用)
```

### 3.7 重置密码

```
PATCH /api/v1/users/{id}/reset-password
请求参数(body): { "password": "newPassword" }
```

## 四、食堂管理模块 `/api/v1/canteens`

### 4.1 获取食堂列表

```
GET /api/v1/canteens?status=1&page=1&size=10

响应: { "code": 200, "data": { "records": [{ "id": 1, "name": "第一食堂（东区）", "description": "...", "address": "...", "image": "...", "status": 1, "windowCount": 5 }], "total": 3, "pages": 1, "current": 1, "size": 10 } }
```

### 4.2 新增食堂

```
POST /api/v1/canteens
Headers: Authorization: <token> (system_admin)
参数: { "name": "...", "description": "...", "address": "...", "image": "..." }
```

### 4.3 更新食堂

```
PUT /api/v1/canteens/{id}
```

### 4.4 删除食堂

```
DELETE /api/v1/canteens/{id}
```

### 4.5 分配食堂管理员

```
PUT /api/v1/canteens/{id}/assign-admin
请求参数(body): { "adminId": 5 }
```

## 五、窗口管理模块 `/api/v1/windows`

### 5.1 获取窗口列表

```
GET /api/v1/windows?canteenId=1

响应: { "code": 200, "data": [{ "id": 1, "canteenId": 1, "name": "1号窗口·麻辣烫", "description": "...", "adminId": 7, "status": 1, "avgRating": 4.5 }] }
```

### 5.2 新增窗口

```
POST /api/v1/windows
参数: { "canteenId": 1, "name": "...", "description": "..." }
```

### 5.3 更新窗口

```
PUT /api/v1/windows/{id}
```

### 5.4 删除窗口

```
DELETE /api/v1/windows/{id}
```

### 5.5 分配窗口管理员

```
PUT /api/v1/windows/{id}/assign-admin?adminId=5
```

## 六、菜品管理模块 `/api/v1/dishes`

### 6.1 获取菜品列表

```
GET /api/v1/dishes?windowId=1&category=main&keyword=&page=1&size=20

响应: { "code": 200, "data": { "records": [{ "id": 1, "windowId": 1, "name": "麻辣烫（大碗）", "price": 15.00, "image": "...", "category": "main", "stock": 50, "status": 1, "sales": 120, "description": "..." }], "total": 8, "pages": 1 } }
```

### 6.2 新增菜品

```
POST /api/v1/dishes
参数: { "windowId": 1, "name": "...", "price": 15.00, "category": "main", "stock": 50, "image": "...", "description": "..." }
```

### 6.3 更新菜品

```
PUT /api/v1/dishes/{id}
```

### 6.4 删除菜品

```
DELETE /api/v1/dishes/{id}
```

### 6.5 更新库存

```
PATCH /api/v1/dishes/{id}/stock?stockCount=30
```

## 七、购物车模块 `/api/v1/cart`

### 7.1 查看购物车

```
GET /api/v1/cart
Headers: Authorization: <token>

响应: { "code": 200, "data": { "items": [{ "id": 1, "dishId": 1, "dishName": "麻辣烫（大碗）", "dishImage": "...", "dishPrice": 15.00, "windowId": 1, "windowName": "1号窗口·麻辣烫", "quantity": 2, "subtotal": 30.00 }], "totalAmount": 30.00, "itemCount": 1 } }
```

### 7.2 添加菜品

```
POST /api/v1/cart
参数: { "dishId": 1, "quantity": 1 }
```

### 7.3 更新数量

```
PUT /api/v1/cart/{id}
参数: { "quantity": 3 }
```

### 7.4 删除单项

```
DELETE /api/v1/cart/{id}
```

### 7.5 清空购物车

```
DELETE /api/v1/cart
```

## 八、订单模块 `/api/v1/orders`

### 8.1 提交订单

```
POST /api/v1/orders
Headers: Authorization: <token>

参数: { "windowId": 1, "items": [{"dishId": 1, "quantity": 2}], "pickupTimeSlot": "11:30-12:00", "remark": "少放辣", "paymentMethod": "alipay" }

响应: { "code": 200, "data": { "orderId": 1001, "orderNo": "202506150001", "pickupNo": "A001", "totalAmount": 45.00 } }
```

### 8.2 获取订单列表

```
GET /api/v1/orders?windowId=1&status=1&page=1&size=10
```

### 8.3 获取订单详情

```
GET /api/v1/orders/{id}
```

### 8.4 支付（支付宝沙箱）

> 原「模拟支付」接口 `POST /api/v1/orders/{id}/pay` **已删除**——它是「调用方说付了就付了」，任何登录用户都能把自己的订单零成本刷成已支付。改为支付宝沙箱电脑网站支付，由三个接口构成。

#### 8.4.1 发起支付

```
POST /api/v1/pay/alipay/{orderId}
Headers: Authorization: <token>

响应: { "code": 200, "data": "<收银台表单 HTML 字符串>" }
```

返回的 HTML 需注入 DOM 后**手动** `form.submit()`（浏览器不执行 `innerHTML` 注入进来的 `<script>`），整页跳转到支付宝收银台。会校验订单归属与状态；若支付宝侧显示该单其实已支付，则直接补齐落库并提示「无需重复支付」。

#### 8.4.2 异步通知（支付宝 → 后端）

```
POST /api/v1/pay/alipay/notify        （无需登录，SaToken 白名单放行）
参数(form): out_trade_no / trade_no / trade_status / total_amount / app_id / sign ...

响应: 纯文本 "success" 或 "failure"
```

处理顺序：验签（RSA2）→ `app_id` 比对 → 状态白名单（`TRADE_SUCCESS` / `TRADE_FINISHED`）→ 金额逐位比对 → 幂等落库。

⚠️ **必须返回纯文本 `success`**，不能走项目统一的 `SaResult` JSON 包装——支付宝只认这个字符串，收到别的会按 4m/10m/… 的节奏重试 25 小时。

#### 8.4.3 主动查询（回跳页调用）

```
POST /api/v1/pay/alipay/{orderId}/sync
Headers: Authorization: <token>

响应: { "code": 200, "data": { "orderId": 311, "orderNo": "202610240002", "paid": true, "orderStatus": 1 } }
```

用户从收银台跳回后由回跳页 `/pay/result` 调用，后端反向 `alipay.trade.query` 查真实状态再落库。两条路径最终都收敛到 `TOrderService#markPaidByAlipay` 这一个落库入口，金额校验与幂等只写一处。

本地 localhost 收不到异步通知（无公网地址），这是开发环境下的主力路径；部署到有公网的环境后异步通知自动生效，本接口退化为一道冗余保险，**代码零改动**。

> **同步返回 vs 异步通知的定位**：把同步返回当作受理结果，异步通知作为最终结果。回跳页 URL 上支付宝带回的参数只用于**定位是哪一单**，绝不能用于判断支付状态（用户手敲一个 `/pay/result?out_trade_no=xxx` 就能伪造）。

### 8.5 取消

```
POST /api/v1/orders/{id}/cancel
参数(body): { "reason": "不想吃了" }
```

### 8.6 接单（食堂管理员）

```
POST /api/v1/orders/{id}/start-prepare
```

### 8.7 制作完成（食堂管理员）

```
POST /api/v1/orders/{id}/finish
```

### 8.8 确认取餐（食堂管理员）

```
POST /api/v1/orders/{id}/pickup
参数(body): { "pickupNo": "A001" }
```

## 九、秒杀模块 `/api/v1/seckill`

权限模型：**活动列表游客可看**（秒杀页在首页引流），活动增删改与预热归 `system_admin`，抢购归 `student`。

### 9.1 活动列表（公开）

```
GET /api/v1/seckill/activities?status=1&page=1&size=20
Headers: Authorization: <token>   （可选，带了才返回 joined）
```

```json
{
  "code": 200,
  "data": {
    "records": [{
      "id": 1, "name": "限时特价：冒菜套餐 5 折",
      "dishId": 3, "dishName": "冒菜套餐", "dishImage": "...", "windowId": 1,
      "originalPrice": 18.00, "seckillPrice": 9.00,
      "seckillStock": 50, "sold": 12, "remaining": 38,
      "preheated": true, "joined": false,
      "status": 1, "statusText": "进行中",
      "startTime": "2026-07-30T11:00:00", "endTime": "2026-07-30T23:00:00",
      "startTimeMillis": 1785380400000, "endTimeMillis": 1785423600000,
      "serverTimeMillis": 1785381000000
    }],
    "total": 1, "current": 1, "size": 20
  }
}
```

四个字段的语义要看清，它们都不是直接从表里读出来的：

- **`remaining` 优先读 Redis**（库存 key），key 不存在才回退 DB 口径 `seckillStock - sold`。所以「未预热」和「已抢光」在数值上可能同形，前端必须连 `preheated` 一起看
- **`preheated`** = 库存 key 是否存在。预热是 `setIfAbsent` 幂等操作，一次即可，前端据此把「预热」按钮置灰
- **`joined`** = 逐条查该用户在本次活动下的一人一单占位 key。**列表是游客可见的，所以游客请求里它恒为 `false`**——那是「不知道你是谁」，不是「你没抢过」
- **`serverTimeMillis`** 与起止时间一起下发，是为了让前端倒计时用**服务端时钟**算差值，而不是拿浏览器的 `Date.now()` 去减（本机时钟偏几分钟，开抢就会提前或延后）

### 9.2 创建活动（系统管理员）

```
POST /api/v1/seckill/activities
Headers: Authorization: <token> (system_admin)

参数: { "name": "限时特价：冒菜套餐 5 折", "dishId": 3, "seckillPrice": 9.00,
        "seckillStock": 50, "startTime": "2026-07-30T11:00:00", "endTime": "2026-07-30T23:00:00" }
```

校验规则（任一不满足返回 `code: 500` + 具体原因）：

| 规则 | 为什么 |
|------|--------|
| 关联菜品存在且已上架 | 下架菜品不能开活动 |
| 秒杀价 > 0 且**低于菜品原价** | 高于原价的「秒杀」是价格欺诈 |
| 秒杀库存 > 0 且**不超过菜品当前库存** | 秒杀单落库时仍会扣菜品库存，配额超过菜品库存 ⇒ 后抢到的人必然落库失败 |
| 结束时间晚于开抢时间 | —— |

创建后若「距开抢 ≤ 60 秒或已在窗口内」，立即预热；其余情况由定时任务兜底。

### 9.3 更新活动（系统管理员）

```
PUT /api/v1/seckill/activities/{id}
```

- **未开始**：全字段可改（`sold` 由后端保留，不接受前端传入）
- **已开始**：**只允许改名称**，价格 / 库存 / 时间一律忽略——改这几项会让 Redis 与 DB 的账对不上

> 未开始的每一次编辑都会**无条件先删除 Redis 库存 key**，再按是否临近开抢决定要不要立刻重预热。
> 因为 `preheat` 是 `setIfAbsent`，key 还在就静默跳过：配额 50 改成 100 会让 Redis 停在 50（少卖 50 份），
> 反向改则凭空多出 50 个名额，且该不一致会持续到 key 过期（活动结束 + 1 小时），不是瞬时抖动。

### 9.4 下架活动（系统管理员）

```
POST /api/v1/seckill/activities/{id}/disable
```

置 `status=0` **并且删除 Redis 库存 key**——只改 DB 不改 Redis 的话，已预热的库存照样能被抢。

### 9.5 删除活动（系统管理员）

```
DELETE /api/v1/seckill/activities/{id}
```

仅「已停用」或「已结束」可删，否则返回「活动未结束，请先下架再删除」。删除时一并清理 Redis 的库存 key 与该活动全部一人一单占位 key（用 `SCAN` 游标分批删，不用会阻塞 Redis 单线程的 `KEYS`）。

**历史订单不受影响**：`t_order.seckill_activity_id` 只是普通列（无外键），订单列表也不 JOIN 活动表。

### 9.6 手动预热（系统管理员）

```
POST /api/v1/seckill/activities/{id}/preheat
```

把 `seckillStock - sold` 写进 Redis，TTL = 距活动结束的秒数 + 3600（多留 1 小时缓冲后自动过期，不留脏数据）。**幂等**，正常由定时任务在开抢前 60 秒自动执行，本接口供演示与压测手动触发。

### 9.7 抢购（学生）

```
POST /api/v1/seckill/activities/{id}/seckill
Headers: Authorization: <token> (student)

参数: { "pickupTimeSlot": "11:30-12:00", "remark": "少放辣", "paymentMethod": "alipay" }
```

request body **可整个省略**，三项都有默认值（时段 `11:30-12:00`、备注空、支付方式 `alipay`）。

```
成功: { "code": 200, "msg": "抢购成功，订单生成中，请到「我的订单」查看并支付" }
```

失败一律是 `code: 500` + 文案，前端按文案区分即可：

| 文案 | 触发条件 | 名额是否已消耗 |
|------|----------|----------------|
| 当前抢购人数过多，请稍后再试 | 信号量满（单机 300 并发上限），快速失败 | 否 |
| 秒杀活动不存在 / 活动已停用 | 活动校验 | 否 |
| 活动尚未开始 / 活动已结束 | 时间窗校验 | 否 |
| 手慢了，套餐已抢光 | Lua 返回 `-1`，库存 ≤ 0 | 否 |
| 每人限抢一份，您已参与过该活动 | Lua 返回 `-2`，占位 key 已存在 | 否 |
| 系统繁忙，请稍后再试 | MQ 投递失败，**已同步回补**库存与占位 | 否（已回补） |

**本接口只做预扣与投递，不建订单**——返回成功时订单还没落库。前端应引导用户去「我的订单」等结果，不要立刻跳订单详情页。

#### 四个阶段

```
① 限流   Semaphore.tryAcquire()              满则快速失败，保护 DB / MQ
② 校验   查一次 DB 拿活动状态 + 时间窗        每次抢购一次 DB 查询，是当前 p50 300ms 的大头
③ 预扣   lua/seckill.lua 原子执行：
           查库存 → SET 一人一单占位(NX) → DECR 库存
         不碰 DB，毫秒级返回
④ 削峰   投递 MQ 消息后立即返回，订单落库交给消费者慢慢做
```

`lua/seckill.lua` 的返回值约定：`>= 0` 成功且值为剩余库存；`-1` 库存不足；`-2` 已抢过；`-3` 库存 key 不存在（未预热，后端会补预热后重试一次）。

#### 三处兜底回补

名额一旦被 Lua 预扣，就绝不能凭空消失。三条失败路径都会调 `compensate`（`lua/compensate.lua`，`INCR 库存 + DEL 占位`）：

1. **MQ 投递失败** → 同步回补，并返回「系统繁忙」
2. **消费者落库失败** → 在消费端回补
3. **用户取消 / 超时取消秒杀订单** → 除回补 Redis 外还要 `sold - 1`（订单创建时 `incrSold` 过）

回补脚本的幂等判据是**「库存 key 与占位 key 同时存在才 INCR」**（占位 key 是名额的存根）。只查库存 key 的话，落库成功后、`ack` 前崩溃导致的消息重投会二次回补，库存变成 5→6→7。

#### 一人一单有两层

- **Redis 层**：`SET seckill:user:{activityId}:{userId}` NX，抢购时拦
- **DB 层**：唯一索引 `(seckill_activity_id, user_id, seckill_active)`。`seckill_active` 是生成列——**非取消的秒杀单为 1、已取消为 NULL，NULL 不占索引槽位**，所以取消后可以再抢

「取消后能重抢」靠的是回补时把占位 key 一起 `DEL`，列表接口的 `joined` 随之回到 `false`。

> Redis 与 DB 的库存对账由 `task/SeckillReconcileTask` 定时巡检，三条判据只告警、**不自动修复**，详见 [README](../README.md) 与 [architecture.md](architecture.md)。

## 十、评价模块 `/api/v1/evaluations`

### 10.1 提交评价

```
POST /api/v1/evaluations
参数: { "windowId": 1, "rating": 5, "content": "非常好吃！", "orderId": 1001 }
```

### 10.2 获取窗口评价

```
GET /api/v1/evaluations?windowId=1&page=1&size=10
```

### 10.3 回复评价（食堂管理员）

```
POST /api/v1/evaluations/{id}/reply
参数(body): { "reply": "谢谢您的支持！" }
```

### 10.4 获取可评价的订单

```
GET /api/v1/evaluations/my-orders?windowId=1
```

## 十一、通知模块 `/api/v1/notifications`

### 11.1 获取通知列表

```
GET /api/v1/notifications?isRead=0&page=1&size=20
Headers: Authorization: <token>
```

### 11.2 获取未读数量

```
GET /api/v1/notifications/unread-count
Headers: Authorization: <token>
```

### 11.3 标记已读

```
PUT /api/v1/notifications/{id}/read
```

### 11.4 一键已读

```
PUT /api/v1/notifications/read-all
```

## 十二、数据统计模块 `/api/v1/stats`

### 12.1 窗口统计（食堂管理员）

```
GET /api/v1/stats/window/{windowId}
Headers: Authorization: <token> (canteen_admin)

响应: { "code": 200, "data": { "todayOrderCount": 45, "todayTotalAmount": 675.00, "pendingOrders": 5, "avgRating": 4.5, "topDishes": [{"name": "...", "sales": 30}], "timeSlotDistribution": [{"slot": "11:30-12:00", "count": 25}], "weeklyTrend": [{"date": "06-09", "count": 40}] } }
```

### 12.2 全局统计（系统管理员）

```
GET /api/v1/stats/overview
Headers: Authorization: <token> (system_admin)

响应: { "code": 200, "data": { "totalUsers": 1500, "totalCanteens": 3, "todayOrders": 320, "avgOrderAmount": 15.50, "windowRatingRanking": [{"windowName": "...", "avgRating": 4.8, "orderCount": 1200}], "monthlyOrderTrend": [{"date": "01", "count": 320}] } }
```

## 十三、文件上传模块 `/api/v1/upload`

```
POST /api/v1/upload
Content-Type: multipart/form-data
参数: file (图片文件)

响应: { "code": 200, "data": "https://.../uploads/xxx.png" }
```

## 十四、WebSocket 接口

### 14.1 连接地址

```
ws://localhost:8099/ws/order?token=<sa-token>
```

### 14.2 推送消息格式

```json
{
    "type": "ORDER_STATUS_UPDATE",
    "data": { "orderId": 1001, "orderNo": "...", "oldStatus": 1, "newStatus": 2, "statusText": "制作完成待取餐", "message": "您的订单已完成，请前往窗口取餐" },
    "timestamp": 1718467200000
}
```

### 14.3 推送消息类型

| type | 说明 |
|------|------|
| ORDER_STATUS_UPDATE | 订单状态变更 |
| PICKUP_REMINDER | 取餐提醒 |
| NEW_ORDER | 新订单通知（食堂管理员） |
