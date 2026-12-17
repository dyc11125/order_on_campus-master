# 校园点餐前端（Order On Campus Frontend）

Vue 3 + Vite + Naive UI 的单页应用，开发时通过代理访问后端 `8099`，构建产物会同步到后端 `static/`，最终由后端单端口托管。

项目整体说明、后端、数据库与演示手册见根目录 [README](../README.md)。

## 技术栈

| 技术 | 用途 |
|---|---|
| Vue 3.5（组合式 API） | 页面与组件 |
| Vite 8 | 开发服务器与构建 |
| Naive UI 2.44 | 组件库 |
| Vue Router 4 | 路由与角色守卫 |
| Pinia 3 | 用户、购物车、通知状态 |
| Axios 1.11 | HTTP 请求与统一拦截 |

## 开发

```bash
npm install
npm run dev
```

- 开发地址：http://localhost:5173
- 代理（`vite.config.js`）：
  - `/api` → `http://localhost:8099`
  - `/ws` → `ws://localhost:8099`
  - `/uploads` → `http://localhost:8099`

## 构建与部署

```bash
npm run build
```

产物在 `dist/`。部署方式是把 `dist/` 同步到后端静态目录，再重打后端 jar：

```bash
# 在仓库根目录
cp -r Order_On_Campus_fronted/dist/. \
      Order_On_Campus_backend/src/main/resources/static/
cd Order_On_Campus_backend
./mvnw -B -DskipTests package
```

> 旧哈希文件会被新构建替换；同步时建议删掉 `static/assets/` 中不再被 `index.html` 引用的旧文件。后端 `static/` 已包含构建产物时，只启动后端即可访问完整页面。

## 目录

```
src/
├── api/            # 按业务拆分的 axios 模块（dish/canteen/order/evaluation/complaint/prep/platform...）
├── components/     # TopNav、SideBar、WsNotifier 等
├── router/         # 路由与角色守卫（publicPaths / meta.role）
├── store/          # Pinia：user / cart / notification
├── utils/          # websocket、alipay 等
└── views/
    ├── student/    # 首页、档口、购物车、订单、榜单、秒杀、支付结果
    ├── admin/      # 商户：菜品、订单、评价、投诉、备餐、统计
    ├── system/     # 平台：食堂、窗口、秒杀、用户、投诉、备餐、运维、统计
    ├── Login.vue / AdminLogin.vue / Profile.vue
    └── NotFound.vue
```

## 角色与入口

| 角色 | 登录页 | 主要入口 |
|---|---|---|
| 学生 | `/login` | `/`、`/canteen/:id`、`/orders`、`/rankings` |
| 食堂管理员 | `/admin-login` | `/admin`、`/admin/complaints`、`/admin/prep` |
| 系统管理员 | `/admin-login` | `/system/*`、`/system/ops`、`/system/complaints` |

演示账号：学生 `2024000 / 123456`；商户 `1020 / admin123`；平台 `1021 / admin123`。

## 请求约定

- Base URL：`/api/v1`
- 鉴权头：`Authorization: <token>`（Sa-Token，裸 token，不加 `Bearer`）
- `code === 401`：登录过期，清 token 并跳登录页
- `code === 403`：业务权限不足（例如食安投诉仅平台可判定），**不登出**，只提示错误
- 全局 Jackson 配置为 `non_null`：后端返回的 null 字段在 JSON 中表现为**字段缺失**，页面统一按「暂无数据」处理

## 新增页面（平台化一期）

- `/rankings`：全站榜 / 各食堂榜
- `/admin/complaints`、`/system/complaints`：投诉工单
- `/admin/prep`、`/system/prep`：备餐建议
- `/system/ops`：重算今日评分 / 重建本周榜单