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

## 九、评价模块 `/api/v1/evaluations`

### 9.1 提交评价

```
POST /api/v1/evaluations
参数: { "windowId": 1, "rating": 5, "content": "非常好吃！", "orderId": 1001 }
```

### 9.2 获取窗口评价

```
GET /api/v1/evaluations?windowId=1&page=1&size=10
```

### 9.3 回复评价（食堂管理员）

```
POST /api/v1/evaluations/{id}/reply
参数(body): { "reply": "谢谢您的支持！" }
```

### 9.4 获取可评价的订单

```
GET /api/v1/evaluations/my-orders?windowId=1
```

## 十、通知模块 `/api/v1/notifications`

### 10.1 获取通知列表

```
GET /api/v1/notifications?isRead=0&page=1&size=20
Headers: Authorization: <token>
```

### 10.2 获取未读数量

```
GET /api/v1/notifications/unread-count
Headers: Authorization: <token>
```

### 10.3 标记已读

```
PUT /api/v1/notifications/{id}/read
```

### 10.4 一键已读

```
PUT /api/v1/notifications/read-all
```

## 十一、数据统计模块 `/api/v1/stats`

### 11.1 窗口统计（食堂管理员）

```
GET /api/v1/stats/window/{windowId}
Headers: Authorization: <token> (canteen_admin)

响应: { "code": 200, "data": { "todayOrderCount": 45, "todayTotalAmount": 675.00, "pendingOrders": 5, "avgRating": 4.5, "topDishes": [{"name": "...", "sales": 30}], "timeSlotDistribution": [{"slot": "11:30-12:00", "count": 25}], "weeklyTrend": [{"date": "06-09", "count": 40}] } }
```

### 11.2 全局统计（系统管理员）

```
GET /api/v1/stats/overview
Headers: Authorization: <token> (system_admin)

响应: { "code": 200, "data": { "totalUsers": 1500, "totalCanteens": 3, "todayOrders": 320, "avgOrderAmount": 15.50, "windowRatingRanking": [{"windowName": "...", "avgRating": 4.8, "orderCount": 1200}], "monthlyOrderTrend": [{"date": "01", "count": 320}] } }
```

## 十二、文件上传模块 `/api/v1/upload`

```
POST /api/v1/upload
Content-Type: multipart/form-data
参数: file (图片文件)

响应: { "code": 200, "data": "https://.../uploads/xxx.png" }
```

## 十三、WebSocket 接口

### 13.1 连接地址

```
ws://localhost:8099/ws/order?token=<sa-token>
```

### 13.2 推送消息格式

```json
{
    "type": "ORDER_STATUS_UPDATE",
    "data": { "orderId": 1001, "orderNo": "...", "oldStatus": 1, "newStatus": 2, "statusText": "制作完成待取餐", "message": "您的订单已完成，请前往窗口取餐" },
    "timestamp": 1718467200000
}
```

### 13.3 推送消息类型

| type | 说明 |
|------|------|
| ORDER_STATUS_UPDATE | 订单状态变更 |
| PICKUP_REMINDER | 取餐提醒 |
| NEW_ORDER | 新订单通知（食堂管理员） |
