# 校园点餐系统 (Order On Campus)

## 📋 项目简介

校园点餐系统是一款面向高校的在线订餐平台，支持学生在线浏览食堂菜单、下单订餐，食堂管理员管理菜品和订单，系统管理员进行全局管控。系统采用前后端分离架构，提供实时订单状态推送和取餐提醒等功能。

## 🏗️ 技术栈

### 后端

| 技术 | 版本 | 说明 |
|------|------|------|
| Spring Boot | 3.5.15 | 核心框架 |
| MyBatis-Plus | 3.5.15 | ORM 框架，简化 CRUD |
| Druid | 1.2.27 | 数据库连接池（druid-spring-boot-3-starter） |
| MySQL | ≥ 8.0 | 关系型数据库 |
| Redis | ≥ 6.0 | 会话缓存（Spring Session）、热点数据缓存 |
| RabbitMQ | ≥ 3.9 | 异步消息、订单状态通知 |
| Sa-Token | 1.45.0 | 登录认证、权限控制 |
| WebSocket | — | 订单状态实时推送 |
| Lombok | — | 简化实体类开发 |
| Maven | ≥ 3.8 | 项目构建管理 |

### 前端

| 技术 | 版本  | 说明      |
|------|-----|---------|
| Vue | 3.5 | 渐进式前端框架 |
| Vite | 8.x | 前端构建工具  |
| Naive UI | 2x  | 组件库     |
|Vue Router| 5x  | 路由管理    |
 | Pinia | -   | 状态管理    |


## 🎯 核心功能

### 1. 用户角色与认证
- **学生** — 通过学号注册/登录，在线浏览菜单、下单、评价
- **食堂管理员** — 绑定对应食堂窗口，管理菜品和订单
- **系统管理员** — 管理系统配置、食堂/窗口、数据统计

### 2. 多食堂/窗口管理
- 系统管理员可添加/编辑/删除食堂（如第一食堂、第二食堂）
- 食堂下设窗口（如 1 号窗口麻辣烫、2 号窗口快餐）
- 食堂管理员仅管理绑定窗口

### 3. 实时菜单查看
- 食堂管理员发布当日菜品（名称、价格、库存、图片、分类）
- 分类：主食 / 小吃 / 饮料
- 学生按食堂/窗口查看菜单，支持分类筛选和关键词搜索
- 库存不足时自动标记「已售罄」

### 4. 在线订餐与下单
- 学生将菜品加入购物车
- 选择预计取餐时间段（如 11:30-12:00、12:00-12:30）
- 订单提交后生成取餐号（如 A001）
- 同一用户未取餐订单最多 3 个（防止囤单）
- 支持支付宝/微信模拟支付

### 5. 订单管理与状态跟踪
- 订单状态：待支付 → 已支付待制作 → 制作完成待取餐 → 已取餐 / 已取消
- 食堂管理员操作：开始制作 → 制作完成 → 确认取餐（扫码或手动）
- 学生端实时查看订单进度
- WebSocket 推送弹窗提醒（如"您的订单已完成，请前往窗口取餐"）

### 6. 取餐提醒与错峰取餐
- 系统按取餐时间段聚合订单，辅助食堂备餐
- 学生出示取餐号，管理员确认取餐
- 超时未取餐（制作完成后 30 分钟）发送二次提醒

### 7. 用户评价系统
- 学生取餐后对菜品/窗口评分（1-5 星）及文字评价
- 食堂管理员可查看评价并回复
- 系统管理员查看各窗口平均评分和差评统计

### 8. 数据统计
- 食堂管理员：日订单量、热门菜品排行、各时段订单分布
- 系统管理员：全校订单量趋势、窗口评分排行榜

## 📁 项目结构

```
Order_On_Campus/
├── Order_On_Campus_backend/                    # 后端项目（Spring Boot）
│   ├── src/main/java/com/xky/order_on_campus_backend/
│   │   └── OrderOnCampusBackendApplication.java  # 启动类
│   ├── src/main/resources/
│   │   └── application.yml                       # 应用配置
│   └── pom.xml                                   # Maven 依赖
│
├── Order_On_Campus_fronted/                    # 前端项目（Vue 3）
│   ├── src/
│   │   ├── App.vue                               # 根组件
│   │   ├── main.js                               # 入口文件
│   │   └── style.css                             # 全局样式
│   ├── package.json                              # 前端依赖
│   └── vite.config.js                            # Vite 配置
│
└── README.md                                   # 项目文档
```

## ⚙️ 后端配置概览

| 配置项 | 值 | 说明 |
|--------|-----|------|
| 服务端口 | `8099` | — |
| 数据库 | `order_on_campus` | MySQL 数据库名 |
| 连接池 | Druid | 初始 5 / 最小空闲 5 / 最大活跃 20 |
| Redis | `localhost:6379` | 数据库 0 |
| RabbitMQ | `localhost:5672` | 虚拟主机 `/` |
| MyBatis-Plus | 驼峰转换、逻辑删除、自增主键 | — |
| Sa-Token | Token 名 `Authorization`，有效期 30 天 | — |
| Druid 监控 | `/druid/*`，账号 `admin` / `admin123` | 开发环境可用 |

## 🚀 快速开始

### 环境要求

| 环境 | 版本要求 |
|------|----------|
| JDK | ≥ 17 |
| Maven | ≥ 3.8 |
| MySQL | ≥ 8.0 |
| Redis | ≥ 6.0 |
| RabbitMQ | ≥ 3.9 |
| Node.js | ≥ 18 |

### 后端启动

```bash
# 1. 启动中间件（MySQL / Redis / RabbitMQ）
docker compose up -d
# 或本地自行安装中间件（数据库名 order_on_campus）

# 2. 初始化数据库
# docker-compose 会自动执行 docs/sql/order_on_campus.sql；
# 本地环境手动执行：
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS order_on_campus DEFAULT CHARSET utf8mb4;"

# 3. 按需修改连接信息（数据库密码、Redis、RabbitMQ）
# 编辑 Order_On_Campus_backend/src/main/resources/application.yml（或根目录 .env）

# 4. 启动后端
cd Order_On_Campus_backend
mvn clean package -DskipTests
java -jar target/Order_On_Campus_backend-0.0.1-SNAPSHOT.jar
```

后端服务地址：http://localhost:8099

Druid 监控面板：http://localhost:8099/druid/

### 前端启动

```bash
cd Order_On_Campus_fronted
npm install
npm run dev
```

前端开发地址：http://localhost:5173

## 📌 开发进度

- [x] 项目初始化（前后端脚手架）
- [x] 数据库表设计与 SQL 脚本（9 张表）
- [x] 后端实体类、Mapper、业务逻辑与接口（11 个 Controller / 9 个 Service）
- [x] 前端页面开发（Vue 3 + Naive UI，构建产物已打进后端 static）
- [x] WebSocket 订单状态实时推送
- [x] RabbitMQ 延迟队列（超时未支付自动取消）
- [x] Docker 部署配置（docker-compose + Nginx）
- [ ] 支付对接（当前为模拟支付）
- [ ] 单元测试补充
- [ ] 限时抢购 / 秒杀模块（规划中）
