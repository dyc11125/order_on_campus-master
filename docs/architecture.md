# 系统架构设计

## 一、整体架构图

```
┌────────────────────────────────────────────────────────┐
│                    客户端层 (Client)                      │
│  ┌──────────────────┐    ┌──────────────────────────┐  │
│  │  Web 浏览器       │    │  移动端 (H5/小程序)       │  │
│  │  (Vue 3 SPA)      │    │  (后续扩展)              │  │
│  └────────┬─────────┘    └───────────┬──────────────┘  │
└───────────┼──────────────────────────┼──────────────────┘
            │                          │
            │      HTTP / WebSocket     │
            ▼                          ▼
┌────────────────────────────────────────────────────────┐
│                  Nginx 反向代理 / 负载均衡               │
└───────────────────────┬────────────────────────────────┘
                        │
                        ▼
┌────────────────────────────────────────────────────────┐
│                    网关 / 安全层                         │
│  ┌────────────────────────────────────────────────┐    │
│  │  Sa-Token 权限拦截   │  CORS 跨域处理            │    │
│  │  Token 认证          │  请求日志记录             │    │
│  └────────────────────────────────────────────────┘    │
└───────────────────────┬────────────────────────────────┘
                        │
                        ▼
┌────────────────────────────────────────────────────────┐
│                  应用层 (Spring Boot 3.5)                 │
│  ┌──────────────┬──────────────┬──────────────────┐    │
│  │ Controller    │   WebSocket   │    Swagger API   │    │
│  │ (REST API)    │   Handler     │    文档           │    │
│  ├──────────────┼──────────────┼──────────────────┤    │
│  │              Service 层      │                   │    │
│  │  ┌─────────┐ ┌─────────┐ ┌──────────────┐     │    │
│  │  │ 用户服务 │ │ 订单服务 │ │  菜品服务    │     │    │
│  │  ├─────────┤ ├─────────┤ ├──────────────┤     │    │
│  │  │ 评价服务 │ │ 统计服务 │ │ 通知服务      │     │    │
│  │  └─────────┘ └─────────┘ └──────────────┘     │    │
│  ├──────────────┼──────────────┼──────────────────┤    │
│  │         Mapper 层 (MyBatis-Plus)              │    │
│  └──────────────┴──────────────┴──────────────────┘    │
└───────────────┬───────────────────┬────────────────────┘
                │                   │
        ┌───────▼───────┐   ┌──────▼───────┐
        │    Redis      │   │  RabbitMQ    │
        │  • 秒杀预扣    │   │  • 秒杀下单   │
        │  • 一人一单    │   │  • 超时取消   │
        │  • 会话缓存    │   │  • 取餐超时   │
        │  • 热点数据    │   │              │
        └───────────────┘   └──────┬───────┘
                                   │
        ┌──────────────────────────▼──────────┐
        │            MySQL 8.0                │
        │  用户 / 食堂 / 窗口 / 菜品 / 购物车   │
        │  订单 / 订单详情 / 评价 / 通知        │
        │  秒杀活动                            │
        └─────────────────────────────────────┘
```

## 二、技术选型说明

### 2.1 后端技术栈

| 技术 | 版本 | 选型理由 |
|------|------|----------|
| Spring Boot | 3.5.15 | 自动配置、嵌入式容器，生态完善 |
| MyBatis-Plus | 3.5+ | 通用 CRUD、分页、Lambda 查询，无需手写 XML |
| MySQL | 8.0 | 成熟稳定，支持 JSON、窗口函数等现代化特性 |
| Redis | 7.x | 高性能内存缓存；秒杀库存预扣与「一人一单」占位、会话管理 |
| RabbitMQ | 3.13 | 可靠消息队列；秒杀异步落库削峰、订单超时取消与取餐超时（延迟队列） |
| Sa-Token | 1.45.0 | 轻量级权限认证框架，比 Shiro 更简洁 |
| Alipay SDK | 4.40.1044.ALL | 支付宝沙箱电脑网站支付（下单 / 验签 / 查询 / 关单） |
| WebSocket | Spring 原生 | 双向实时通信，订单状态实时推送到前端 |
| Swagger | SpringDoc (OpenAPI 3.0) | 自动生成 API 文档，支持在线调试 |
| Druid | 1.2+ | 数据库连接池 + SQL 监控面板 |
| BCrypt | - | 密码加密存储 |

### 2.2 前端技术栈

| 技术 | 版本 | 选型理由 |
|------|------|----------|
| Vue 3 | 3.5+ | Composition API、性能优化 |
| Naive UI | 2.44+ | 组件丰富、TypeScript 友好、按需加载 |
| Vue Router | 4.x | Vue 3 官方路由管理、动态路由、路由守卫 |
| Pinia | 3.x | Vue 3 官方状态管理 |
| Vite | 8.x | 极速 HMR、Rollup 构建、原生 ESM |
| Axios | 1.x | HTTP 请求封装、拦截器 |
| @vicons/ionicons5 | - | 图标库 |

### 2.3 架构风格

- **前后端分离**：后端提供 RESTful API，前端 SPA 独立部署，或后端托管前端静态文件
- **RESTful 设计**：统一 SaResult 响应格式 `{code, msg, data}`
- **无状态认证**：基于 Token (Sa-Token) 的无状态认证，请求头 `Authorization: <token>`
- **实时通信**：WebSocket 实现订单状态实时推送

## 三、系统模块划分

### 3.1 后端模块

```
com.dyc.ooc
├── config/                 # 配置类
│   ├── GlobalExceptionHandler   # 全局异常处理
│   ├── SaTokenConfig            # Sa-Token 权限配置
│   ├── SwaggerConfig            # SpringDoc 配置
│   ├── WebConfig                # CORS 跨域 + 静态资源
│   ├── WebSocketConfig          # WebSocket 端点配置
│   ├── RabbitMQConfig           # 队列 / 交换机 / 延迟队列声明
│   ├── StpInterfaceImpl         # Sa-Token 角色与权限来源
│   └── AlipayConfig             # 支付宝客户端与密钥配置
│
├── controller/             # 控制器层
│   ├── SecurityController       # 认证接口（登录/注册/登出/个人信息）
│   ├── UserController           # 用户管理接口（CRUD/重置密码）
│   ├── CanteensController       # 食堂管理接口
│   ├── WindowController         # 窗口管理接口
│   ├── DishesController         # 菜品管理接口
│   ├── CartController           # 购物车接口
│   ├── OrderController          # 订单接口（含状态流转）
│   ├── PaymentController        # 支付宝支付接口（发起/异步通知/主动查询）
│   ├── SeckillController        # 秒杀活动与抢购接口
│   ├── EvaluationController     # 评价接口
│   ├── NotificationController   # 通知接口
│   ├── StatsController          # 数据统计接口（窗口/全局）
│   └── UploadController         # 文件上传接口
│
├── service/                # 业务逻辑层
│   ├── TUserService 及 impl/
│   ├── TCanteenService 及 impl/
│   ├── TWindowService 及 impl/
│   ├── TDishService 及 impl/
│   ├── TCartService 及 impl/
│   ├── TOrderService 及 impl/
│   ├── TOrderDetailService 及 impl/
│   ├── TSeckillActivityService 及 impl/   # 秒杀活动（库存预热 / 占位 key 统计）
│   ├── AlipayService 及 impl/             # 支付宝下单 / 验签 / 查询 / 关单
│   ├── TEvaluationService 及 impl/
│   ├── TNotificationService 及 impl/
│   ├── StatsService 及 impl/
│   └── AdminInitializer         # 管理员账号初始化
│
├── mapper/                 # MyBatis-Plus Mapper
│   ├── TUserMapper
│   ├── TCanteenMapper
│   ├── TWindowMapper
│   ├── TDishMapper              # 含原子扣减 / 归还库存 SQL
│   ├── TCartMapper
│   ├── TOrderMapper
│   ├── TOrderDetailMapper
│   ├── TSeckillActivityMapper
│   ├── TEvaluationMapper
│   └── TNotificationMapper
│
├── domain/pojo/            # 数据库实体类
│   ├── TUser                   # 用户表
│   ├── TCanteen                # 食堂表
│   ├── TWindow                 # 窗口表
│   ├── TDish                   # 菜品表
│   ├── TCart                   # 购物车表
│   ├── TOrder                  # 订单表
│   ├── TOrderDetail            # 订单详情表
│   ├── TSeckillActivity        # 秒杀活动表
│   ├── TEvaluation             # 评价表
│   ├── TNotification           # 通知表
│   └── PageResult              # 分页结果
│
├── domain/VO/              # 视图对象（数据传输）
│   ├── CartVO                   # 购物车视图
│   ├── OrderDetailVO            # 订单详情视图
│   ├── OrderListVO              # 订单列表视图
│   ├── OrderSubmitVO            # 订单提交结果
│   ├── SeckillActivityVO        # 秒杀活动视图
│   ├── AlipayTradeVO            # 支付宝收银台表单
│   ├── PaySyncVO                # 支付状态同步结果
│   ├── EvaluationVO             # 评价视图
│   ├── EvaluationPageVO         # 评价分页
│   ├── WindowStatsVO            # 窗口统计
│   ├── OverviewStatsVO          # 全局统计
│   ├── DailyRevenueVO           # 日营收统计
│   └── WsMessageVO              # WebSocket 消息
│
├── mq/                     # 消息队列
│   ├── SeckillOrderSender       # 秒杀下单消息投递
│   ├── SeckillOrderConsumer     # 秒杀异步落库（含失败回补库存）
│   ├── OrderDelaySender         # 订单超时延迟消息投递
│   └── OrderTimeoutConsumer     # 超时取消（删单前先反查支付宝交易）
│
├── task/                   # 定时任务
│   ├── SeckillPreheatTask       # 秒杀活动开始前预热库存到 Redis
│   └── SeckillReconcileTask     # 秒杀链路一致性巡检（只告警不自动修）
│
├── websocket/              # WebSocket
│   ├── OrderWebSocketHandler    # 订单推送处理器
│   └── WebSocketSessionManager  # 会话管理
│
└── OrderOnCampusBackendApplication.java  # 启动类
```

### 3.2 前端模块

```
src/
├── views/                  # 页面组件
│   ├── Login.vue               # 学生登录/注册（含演示账号下拉）
│   ├── AdminLogin.vue           # 管理员登录（含演示账号下拉）
│   ├── ForgotPassword.vue       # 忘记密码
│   ├── Profile.vue              # 个人设置（修改资料/密码）
│   ├── NotFound.vue             # 404 页面
│   │
│   ├── student/                 # 学生端
│   │   ├── CanteenList.vue       # 食堂列表（Hero 轮播）
│   │   ├── MenuView.vue          # 菜单查看（窗口切换+评价）
│   │   ├── Seckill.vue           # 秒杀活动（抢购入口）
│   │   ├── Cart.vue              # 购物车
│   │   ├── MyOrders.vue          # 我的订单
│   │   ├── OrderDetail.vue       # 订单详情
│   │   └── PayResult.vue         # 支付回跳页（主动查询兜底 + 多单续付）
│   │
│   ├── admin/                   # 食堂管理员端
│   │   ├── Dashboard.vue         # 管理台首页
│   │   ├── DishManage.vue        # 菜品管理
│   │   ├── OrderManage.vue       # 订单管理
│   │   ├── EvaluationView.vue    # 评价查看
│   │   └── StatsView.vue         # 窗口数据统计
│   │
│   └── system/                  # 系统管理员端
│       ├── CanteenManage.vue     # 食堂管理
│       ├── WindowManage.vue      # 窗口管理
│       ├── UserManage.vue        # 用户管理
│       ├── SeckillManage.vue     # 秒杀活动管理
│       └── SystemStats.vue       # 全局数据统计
│
├── components/             # 公共组件
│   ├── TopNav.vue               # 学生端顶部导航
│   ├── SideBar.vue              # 管理端侧边栏
│   ├── UploadImage.vue          # 图片上传
│   └── WsNotifier.vue           # WebSocket 订单通知
│
├── router/                 # 路由配置
│   └── index.js                 # 路由表 + 导航守卫
│
├── store/                  # 状态管理 (Pinia)
│   ├── user.js                  # 用户状态（登录/角色/权限）
│   ├── cart.js                  # 购物车状态
│   └── notification.js          # 通知状态
│
├── api/                    # API 接口封装
│   ├── request.js              # Axios 实例 + 拦截器
│   ├── auth.js                 # 认证相关
│   ├── canteen.js              # 食堂+窗口（canteenApi + windowApi）
│   ├── window.js               # 窗口独立 API
│   ├── dish.js                 # 菜品相关
│   ├── cart.js                 # 购物车
│   ├── order.js                # 订单（含状态流转）
│   ├── pay.js                  # 支付宝支付（发起 / 主动查询）
│   ├── seckill.js              # 秒杀活动与抢购
│   ├── evaluation.js           # 评价
│   ├── notification.js         # 通知
│   ├── stats.js                # 统计
│   └── upload.js               # 文件上传
│
└── utils/                  # 工具函数
    ├── websocket.js            # WebSocket 客户端
    ├── alipay.js               # 支付发起与多单游标（三个支付入口共用）
    └── demoAccounts.js         # 登录页演示账号下拉数据（演示环境专用，上线前删）
```

## 四、核心业务流程

### 4.1 用户登录流程

```
学生登录: 学号 + 密码 → 后端验证 → 返回 Token + 角色 + 用户信息 → 前端存储 → 跳转首页
管理员登录: /admin-login → 账号 + 密码 → 验证角色权限 → 跳转对应管理台
注册: 填写学号/姓名/密码 → 验证学号唯一性 → BCrypt 加密 → 存入数据库
```

### 4.2 订餐流程

```
浏览菜单 → 加入购物车 → 选择窗口 → 确认订单 → 选择取餐时段 → 
支付宝沙箱支付(电脑网站支付) → 异步通知验签/主动查询兜底 → 幂等落库 → 生成取餐号 → 食堂端接收订单 → 开始制作 → 制作完成 → 
WebSocket 推送通知 → 学生取餐 → 核验取餐号 → 确认 → 评价
```

### 4.3 订单状态流转

```
待支付(0) ──→ 已支付待制作(1) ──→ 制作完成待取餐(2) ──→ 已取餐(3)
  │                                │
  └──→ 已取消(4)                  └──→ 超时未取餐(WebSocket 提醒)
```

## 五、关键技术设计

### 5.1 WebSocket 实时推送

- 学生端建立 WebSocket 连接（端点 `/ws/order`）
- 订单状态变更时，OrderController 调用 WebSocketHandler 推送消息
- 消息格式 `WsMessageVO`（type + data + timestamp）
- 前端 `WsNotifier.vue` + `websocket.js` 接收并弹窗提醒

### 5.2 环境变量与配置管理

所有敏感信息（数据库密码、Token、中间件密码）通过 `.env` 文件注入，仓库中 `.env.example` 仅提供模板。

application.yml 使用 `${VAR:default}` 占位符，docker-compose.yml 使用 `${VAR}` 引用。

```
┌─ .env（本地，不提交 Git）─┐    ┌─ 仓库中（Gitee）────────┐
│ DB_PASSWORD=xxx          │───→│ password: ${DB_PASSWORD} │
│ REDIS_PASSWORD=xxx       │    │ （只有占位符，无真实密码）  │
└──────────────────────────┘    └──────────────────────────┘
```

### 5.3 Sa-Token 权限模型

| 角色 | 路由标识 | 说明 |
|------|----------|------|
| 学生 | `student` | 浏览菜单、下单、评价、个人设置 |
| 食堂管理员 | `canteen_admin` | 管理菜品、处理订单、查看窗口统计 |
| 系统管理员 | `system_admin` | 管理食堂/窗口/用户、全局统计 |

## 六、安全设计

1. **密码加密**：BCrypt 加密存储
2. **Token 认证**：Sa-Token 管理登录会话，支持过期自动续期
3. **权限拦截**：路由守卫 + 接口级角色验证
4. **防重复提交**：数据库唯一约束 + 业务层校验
5. **SQL 注入防护**：MyBatis-Plus 参数预编译
6. **配置保密**：所有密码通过 `.env` 注入，仓库只存 `${VAR}` 占位符
7. **Druid 监控面板**：限内网访问，独立认证
