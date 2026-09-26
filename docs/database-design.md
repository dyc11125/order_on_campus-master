# 数据库设计333

## 一、ER 图（实体关系）

```
┌─────────────┐       ┌──────────────┐       ┌──────────────┐
│    t_user   │       │  t_canteen   │       │  t_window    │
│─────────────│       │──────────────│       │──────────────│
│ id (PK)     │       │ id (PK)      │       │ id (PK)      │
│ user_id     │──┐    │ name         │──┐    │ name         │
│ username    │  │    │ description  │  │    │ canteen_id(FK)──┐
│ password    │  │    │ address      │  │    │ admin_id(FK) ──┐│
│ real_name   │  │    │ image        │  │    │ status       │││
│ phone       │  │    │ status       │  │    │ sort_order   │││
│ email       │  │    │ sort_order   │  │    │ create_time  │││
│ role        │  │    │ create_time  │  │    │ update_time  │││
│ avatar      │  │    │ update_time  │  │    └──────────────┘││
│ status      │  │    └──────────────┘  │                    ││
│ create_time │  │                      │                    ││
│ update_time │  │                      │                    ││
└──────┬──────┘  │                      │                    ││
       │         │                      │                    ││
       │  ┌──────┘     ┌──────────┐     │                    ││
       │  │            │  t_dish  │     │                    ││
       │  │            │──────────│     │                    ││
       │  │            │ id (PK)  │     │                    ││
       │  │            │ window_id(FK)──┘                    ││
       │  │            │ name     │                          ││
       │  │            │ price    │                          ││
       │  │            │ image    │                          ││
       │  │            │ category │                          ││
       │  │            │ stock    │                          ││
       │  │            │ status   │                          ││
       │  │            │ sales    │                          ││
       │  │            │ description                         ││
       │  │            │ create_time                         ││
       │  │            │ update_time                         ││
       │  │            └──────────┘                          ││
       │  │                                                  ││
       │  │  ┌─────────────────────┐                         ││
       │  │  │      t_order        │                         ││
       │  │  │─────────────────────│                         ││
       │  └──│ user_id (FK) ───────┘                         ││
       │     │ id (PK)              │       ┌─────────────┐  ││
       │     │ order_no             │       │   t_cart    │  ││
       │     │ window_id (FK) ──────┼───────┤─────────────│  ││
       │     │ pickup_no            │       │ id (PK)     │  ││
       │     │ pickup_time_slot     │       │ user_id(FK) │  ││
       │     │ status               │       │ dish_id(FK) │  ││
       │     │ total_amount         │       │ window_id   │  ││
       │     │ payment_method       │       │ quantity    │  ││
       │     │ remark               │       │ create_time │  ││
       │     │ create_time          │       └─────────────┘  ││
       │     │ pay_time             │                        ││
       │     │ accept_time          │                        ││
       │     │ finish_time          │                        ││
       │     │ pickup_time          │                        ││
       │     │ cancel_time          │                        ││
       │     │ cancel_reason        │                        ││
       │     └───────┬─────────────┘                        ││
       │             │                                       ││
       │             │  ┌──────────────────┐                 ││
       │             │  │ t_order_detail   │                 ││
       │             │  │──────────────────│                 ││
       │             │  │ id (PK)          │                 ││
       │             └──│ order_id (FK)    │                 ││
       │                │ dish_id (FK) ────┼─────────────────┘│
       │                │ dish_name        │                  │
       │                │ dish_image       │                  │
       │                │ dish_price       │                  │
       │                │ quantity         │                  │
       │                │ subtotal         │                  │
       │                └──────────────────┘                  │
       │                                                      │
       │  ┌───────────────────────────────────┐               │
       │  │         t_evaluation              │               │
       │  │───────────────────────────────────│               │
       │  │ id (PK)                           │               │
       │  │ order_id (FK) UNIQUE              │               │
       │  │ user_id (FK) ─────────────────────┘               │
       │  │ window_id (FK) ───────────────────────────────────┘
       │  │ rating
       │  │ content
       │  │ reply
       │  │ create_time
       │  │ reply_time
       │  └───────────────────────────────────┘
       │
       │  ┌────────────────────────────┐
       │  │     t_notification         │
       │  │────────────────────────────│
       │  │ id (PK)                    │
       │  │ user_id (FK) ──────────────┘
       │  │ order_id (FK) ───────────────┐
       │  │ title                       │
       │  │ content                     │
       │  │ type                        │
       │  │ is_read                     │
       │  │ create_time                 │
       │  └─────────────────────────────┘
```

## 二、表结构设计

### 2.1 用户表 `t_user`

| 字段名 | 类型 | 约束 | 说明 |
|--------|------|------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 用户 ID |
| user_id | VARCHAR(20) | UNIQUE, NOT NULL | 学号/工号（登录账号） |
| username | VARCHAR(50) | NOT NULL | 用户名 |
| password | VARCHAR(255) | NOT NULL | 密码（BCrypt 加密） |
| real_name | VARCHAR(50) | NOT NULL | 真实姓名 |
| phone | VARCHAR(20) | - | 手机号 |
| email | VARCHAR(100) | - | 邮箱 |
| role | VARCHAR(20) | NOT NULL, DEFAULT 'student' | student / canteen_admin / system_admin |
| avatar | VARCHAR(500) | - | 头像 URL |
| status | TINYINT | DEFAULT 1 | 1-正常 0-禁用 |
| create_time | DATETIME | DEFAULT CURRENT_TIMESTAMP | 创建时间 |
| update_time | DATETIME | DEFAULT CURRENT_TIMESTAMP ON UPDATE | 更新时间 |

### 2.2 食堂表 `t_canteen`

| 字段名 | 类型 | 约束 | 说明 |
|--------|------|------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 食堂 ID |
| name | VARCHAR(100) | NOT NULL | 食堂名称 |
| description | VARCHAR(500) | - | 描述 |
| address | VARCHAR(200) | - | 地址 |
| image | VARCHAR(500) | - | 食堂图片 |
| status | TINYINT | DEFAULT 1 | 1-营业 0-歇业 |
| sort_order | INT | DEFAULT 0 | 排序 |
| create_time | DATETIME | DEFAULT CURRENT_TIMESTAMP | 创建时间 |
| update_time | DATETIME | DEFAULT CURRENT_TIMESTAMP ON UPDATE | 更新时间 |

### 2.3 窗口表 `t_window`

| 字段名 | 类型 | 约束 | 说明 |
|--------|------|------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 窗口 ID |
| canteen_id | BIGINT | FK, NOT NULL | 所属食堂 |
| name | VARCHAR(100) | NOT NULL | 窗口名称 |
| description | VARCHAR(500) | - | 描述 |
| admin_id | BIGINT | FK, UNIQUE | 管理员用户 ID |
| image | VARCHAR(500) | - | 窗口图片 |
| status | TINYINT | DEFAULT 1 | 1-营业 0-歇业 |
| sort_order | INT | DEFAULT 0 | 排序 |
| create_time | DATETIME | DEFAULT CURRENT_TIMESTAMP | 创建时间 |
| update_time | DATETIME | DEFAULT CURRENT_TIMESTAMP ON UPDATE | 更新时间 |

### 2.4 菜品表 `t_dish`

| 字段名 | 类型 | 约束 | 说明 |
|--------|------|------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 菜品 ID |
| window_id | BIGINT | FK, NOT NULL | 所属窗口 |
| name | VARCHAR(100) | NOT NULL | 菜品名称 |
| price | DECIMAL(10,2) | NOT NULL | 价格 |
| image | VARCHAR(500) | - | 菜品图片 |
| category | VARCHAR(20) | NOT NULL | main-主食 / snack-小吃 / drink-饮料 |
| stock | INT | NOT NULL, DEFAULT 0 | 库存 |
| status | TINYINT | DEFAULT 1 | 1-上架 0-下架 |
| sales | INT | DEFAULT 0 | 已售数量 |
| description | VARCHAR(500) | - | 菜品描述 |
| create_time | DATETIME | DEFAULT CURRENT_TIMESTAMP | 创建时间 |
| update_time | DATETIME | DEFAULT CURRENT_TIMESTAMP ON UPDATE | 更新时间 |

### 2.5 购物车表 `t_cart`

| 字段名 | 类型 | 约束 | 说明 |
|--------|------|------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 购物车项 ID |
| user_id | BIGINT | FK, NOT NULL | 用户 ID |
| dish_id | BIGINT | FK, NOT NULL | 菜品 ID |
| window_id | BIGINT | NOT NULL | 窗口 ID |
| quantity | INT | NOT NULL, DEFAULT 1 | 数量 |
| create_time | DATETIME | DEFAULT CURRENT_TIMESTAMP | 创建时间 |

### 2.6 订单表 `t_order`

| 字段名 | 类型 | 约束 | 说明 |
|--------|------|------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 订单 ID |
| order_no | VARCHAR(32) | UNIQUE, NOT NULL | 订单编号 |
| user_id | BIGINT | FK, NOT NULL | 用户 ID |
| window_id | BIGINT | FK, NOT NULL | 窗口 ID |
| pickup_no | VARCHAR(10) | NOT NULL | 取餐号 |
| pickup_time_slot | VARCHAR(50) | NOT NULL | 取餐时间段 |
| status | TINYINT | NOT NULL | 0-待支付 1-待制作 2-待取餐 3-已取餐 4-已取消 |
| total_amount | DECIMAL(10,2) | NOT NULL | 总金额 |
| payment_method | VARCHAR(20) | - | alipay / wechat |
| remark | VARCHAR(200) | - | 备注 |
| create_time | DATETIME | DEFAULT CURRENT_TIMESTAMP | 下单时间 |
| pay_time | DATETIME | - | 支付时间 |
| accept_time | DATETIME | - | 接单时间 |
| finish_time | DATETIME | - | 制作完成时间 |
| pickup_time | DATETIME | - | 取餐时间 |
| cancel_time | DATETIME | - | 取消时间 |
| cancel_reason | VARCHAR(200) | - | 取消原因 |

### 2.7 订单详情表 `t_order_detail`

| 字段名 | 类型 | 约束 | 说明 |
|--------|------|------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 详情 ID |
| order_id | BIGINT | FK, NOT NULL | 订单 ID |
| dish_id | BIGINT | FK, NOT NULL | 菜品 ID |
| dish_name | VARCHAR(100) | NOT NULL | 菜品名称（快照） |
| dish_image | VARCHAR(500) | - | 菜品图片（快照） |
| dish_price | DECIMAL(10,2) | NOT NULL | 单价（快照） |
| quantity | INT | NOT NULL | 数量 |
| subtotal | DECIMAL(10,2) | NOT NULL | 小计 |

### 2.8 评价表 `t_evaluation`

| 字段名 | 类型 | 约束 | 说明 |
|--------|------|------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 评价 ID |
| order_id | BIGINT | FK, UNIQUE | 订单 ID（唯一，一单一评） |
| user_id | BIGINT | FK, NOT NULL | 用户 ID |
| window_id | BIGINT | FK, NOT NULL | 窗口 ID |
| rating | TINYINT | NOT NULL | 评分 1-5 |
| content | VARCHAR(500) | - | 评价内容 |
| reply | VARCHAR(500) | - | 商家回复 |
| create_time | DATETIME | DEFAULT CURRENT_TIMESTAMP | 评价时间 |
| reply_time | DATETIME | - | 回复时间 |

### 2.9 通知表 `t_notification`

| 字段名 | 类型 | 约束 | 说明 |
|--------|------|------|------|
| id | BIGINT | PK, AUTO_INCREMENT | 通知 ID |
| user_id | BIGINT | FK, NOT NULL | 接收用户 |
| order_id | BIGINT | FK | 关联订单 |
| title | VARCHAR(100) | NOT NULL | 标题 |
| content | VARCHAR(500) | - | 内容 |
| type | VARCHAR(20) | NOT NULL | order_status / pickup_remind / system |
| is_read | TINYINT | DEFAULT 0 | 0-未读 1-已读 |
| create_time | DATETIME | DEFAULT CURRENT_TIMESTAMP | 创建时间 |

## 三、索引策略

| 表 | 索引字段 | 类型 | 用途 |
|------|----------|------|------|
| t_user | user_id | UNIQUE | 登录查询 |
| t_user | role | INDEX | 角色筛选 |
| t_window | canteen_id | INDEX | 按食堂查窗口 |
| t_window | admin_id | UNIQUE | 管理员唯一绑定 |
| t_dish | window_id | INDEX | 按窗口查菜品 |
| t_dish | category | INDEX | 分类筛选 |
| t_cart | (user_id, dish_id) | UNIQUE | 防重复 |
| t_order | user_id | INDEX | 用户订单 |
| t_order | window_id | INDEX | 窗口订单 |
| t_order | status | INDEX | 状态筛选 |
| t_order | create_time | INDEX | 按时间排序 |
| t_order_detail | order_id | INDEX | 订单明细 |
| t_evaluation | order_id | UNIQUE | 一单一评 |
| t_evaluation | window_id | INDEX | 窗口评价 |
| t_notification | user_id | INDEX | 用户通知 |

## 四、数据字典

### 4.1 订单状态

| 值 | 状态 | 说明 |
|----|------|------|
| 0 | 待支付 | 下单未支付 |
| 1 | 已支付待制作 | 等待食堂接单 |
| 2 | 制作完成待取餐 | 等待学生取餐 |
| 3 | 已取餐 | 订单完成 |
| 4 | 已取消 | 用户或管理员取消 |

### 4.2 菜品分类

| 值 | 显示名 |
|----|--------|
| main | 主食 |
| snack | 小吃 |
| drink | 饮料 |

### 4.3 角色枚举

| 值 | 显示名 | 说明 |
|----|--------|------|
| student | 学生 | 浏览菜单、下单、评价 |
| canteen_admin | 食堂管理员 | 管理菜品订单 |
| system_admin | 系统管理员 | 全局管理 |
