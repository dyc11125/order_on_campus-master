# 部署指南

## 一、环境准备

### 1.1 服务器要求

| 环境 | 最低 | 推荐 |
|------|------|------|
| CPU | 2 核 | 4 核 |
| 内存 | 4 GB | 8 GB |
| 磁盘 | 40 GB | 80 GB |
| 操作系统 | CentOS 7+ / Ubuntu 20.04+ | Ubuntu 22.04 LTS |

### 1.2 端口规划

| 服务 | 端口 | 说明 |
|------|------|------|
| Spring Boot | 8099 | 后端 API |
| MySQL | 3306 (容器内部) | 数据库 |
| Redis | 6379 (容器内部) | 缓存 |
| RabbitMQ | 5672 (容器内部) | 消息队列 |
| RabbitMQ 管理 | 15672 (容器内) | 管理面板 |
| Nginx | 80 | 前端 + 反向代理 |
| Vue 开发 | 5173 | 前端开发服务器（Vite 默认端口） |

> 生产环境中间件端口不映射到宿主机公网，仅 Docker 内网通信。

---

## 二、Docker 部署（推荐）

项目已配置 `docker-compose.yml`，一键启动全部服务。

### 2.1 安装 Docker

```bash
curl -fsSL https://get.docker.com | bash
sudo systemctl enable docker
sudo systemctl start docker

# 安装 Docker Compose
sudo curl -L "https://github.com/docker/compose/releases/latest/download/docker-compose-$(uname -s)-$(uname -m)" -o /usr/local/bin/docker-compose
sudo chmod +x /usr/local/bin/docker-compose
```

### 2.2 配置文件

**复制环境变量模板**：

```bash
cp .env.example .env
# 编辑 .env 填入真实密码
vim .env
```

`.env` 文件内容（不提交 Git）：

```bash
DB_HOST=mysql
DB_PORT=3306
DB_NAME=order_on_campus
DB_USER=root
DB_PASSWORD=你的数据库密码
REDIS_HOST=redis
REDIS_PORT=6379
REDIS_PASSWORD=你的Redis密码
RABBITMQ_HOST=rabbitmq
RABBITMQ_PORT=5672
RABBITMQ_USER=guest
RABBITMQ_PASSWORD=你的RabbitMQ密码
DRUID_PASSWORD=你的Druid密码

# 支付宝沙箱（可留空：留空时后端照常启动，支付接口返回「支付宝未配置」）
ALIPAY_APP_ID=
ALIPAY_PRIVATE_KEY=
ALIPAY_PUBLIC_KEY=
# 异步通知必须公网可达；本地/内网部署留空，支付结果由「主动查询」兜底同步
ALIPAY_NOTIFY_URL=
ALIPAY_RETURN_URL=http://localhost:8099/pay/result
```

### 2.3 启动服务

```bash
# 构建并启动
docker-compose build
docker-compose up -d

# 查看日志
docker-compose logs -f backend

# 查看状态
docker-compose ps

# 停止
docker-compose down

# 重置数据（谨慎！）
docker-compose down -v
```

### 2.4 服务架构

```
docker-compose up -d
        ↓
┌─────────────────────────────────────────┐
│  Nginx (80)  ← 前端静态文件              │
│       ↓ 反向代理 /api/                   │
│  Spring Boot (8099)  ← 后端 API          │
│       ↓                                  │
│  MySQL    → 内部 3306                    │
│  Redis    → 内部 6379                    │
│  RabbitMQ → 内部 5672                    │
└─────────────────────────────────────────┘
```

---

## 三、手动部署

### 3.1 环境安装

#### JDK 17+

```bash
sudo apt update && sudo apt install openjdk-17-jdk -y
java -version
```

#### MySQL 8.0

```bash
sudo apt install mysql-server -y
sudo mysql_secure_installation

mysql -u root -p <<SQL
CREATE DATABASE IF NOT EXISTS order_on_campus DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
FLUSH PRIVILEGES;
SQL
```

#### Redis

```bash
sudo apt install redis-server -y
# 设置密码: sudo vim /etc/redis/redis.conf → requirepass <密码>
```

#### RabbitMQ

```bash
sudo apt install rabbitmq-server -y
sudo rabbitmq-plugins enable rabbitmq_management
# 修改默认密码: sudo rabbitmqctl change_password guest <新密码>
```

### 3.2 后端构建

```bash
cd Order_On_Campus_backend

# 设置环境变量（或创建 .env）
export DB_HOST=localhost
export DB_PORT=3306
export DB_NAME=order_on_campus
export DB_USER=root
export DB_PASSWORD=<密码>

# 编译
mvn clean package -DskipTests

# 启动
java -jar target/Order_On_Campus_backend-*.jar
```

### 3.3 前端构建

```bash
cd Order_On_Campus_fronted
npm install
npm run build

# 静态文件输出到 dist/，可放到后端 static 目录或 Nginx 托管
```

### 3.4 Nginx 配置

```nginx
server {
    listen 80;
    server_name your-domain.com;

    # 前端 SPA
    location / {
        root /var/www/order-campus;
        index index.html;
        try_files $uri $uri/ /index.html;
    }

    # API 反向代理
    location /api/ {
        proxy_pass http://127.0.0.1:8099;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    }

    # WebSocket
    location /ws/ {
        proxy_pass http://127.0.0.1:8099;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_read_timeout 3600s;
    }
}
```

```bash
sudo nginx -t && sudo systemctl reload nginx
```

---

## 四、环境变量说明

所有密码和敏感配置通过环境变量注入，不写在代码中。

| 变量 | 说明 | 默认值 |
|------|------|--------|
| DB_HOST | 数据库地址 | localhost |
| DB_PORT | 数据库端口 | 3306 |
| DB_NAME | 数据库名 | order_on_campus |
| DB_USER | 数据库用户 | root |
| DB_PASSWORD | 数据库密码 | _(必填)_ |
| REDIS_HOST | Redis 地址 | localhost |
| REDIS_PORT | Redis 端口 | 6379 |
| REDIS_PASSWORD | Redis 密码 | _(空)_ |
| RABBITMQ_HOST | RabbitMQ 地址 | localhost |
| RABBITMQ_PORT | RabbitMQ 端口 | 5672 |
| RABBITMQ_USER | RabbitMQ 用户 | guest |
| RABBITMQ_PASSWORD | RabbitMQ 密码 | guest |
| DRUID_PASSWORD | Druid 面板密码（用户名固定为 `admin`，写在 `application.yml` 里） | admin123 |
| DRUID_ENABLED | 开关 Druid 监控面板 | true |
| SPRINGDOC_ENABLED | 开关 Swagger 文档 | true |
| WEBSOCKET_ALLOWED_ORIGINS | WebSocket 允许的跨域来源（多个逗号分隔） | * |
| ALIPAY_APP_ID | 支付宝沙箱 APPID | _(空)_ |
| ALIPAY_PRIVATE_KEY | 应用私钥（PKCS8） | _(空)_ |
| ALIPAY_PUBLIC_KEY | **支付宝公钥**（不是自己的应用公钥） | _(空)_ |
| ALIPAY_GATEWAY_URL | 支付宝网关 | 沙箱网关 |
| ALIPAY_NOTIFY_URL | 异步通知地址（须公网可达） | _(空=不下发该参数)_ |
| ALIPAY_RETURN_URL | 同步回跳地址 | http://localhost:8099/pay/result |

> 沙箱三要素（`ALIPAY_APP_ID` / `ALIPAY_PRIVATE_KEY` / `ALIPAY_PUBLIC_KEY`）**任意缺失都不影响后端启动**，
> 只是调用支付接口时返回「支付宝未配置」，其余功能照常。

**使用方式**：

- 本地开发：`source .env` 后启动
- Docker：docker-compose 自动读取 `.env`
- systemd：在 service 文件中配置 `EnvironmentFile`

---

## 五、自动化部署

### 5.1 Crontab 定时拉取

```bash
# 服务器上创建脚本 /opt/deploy.sh
#!/bin/bash
cd /opt/order_on_campus
BEFORE=$(git rev-parse HEAD)
git pull origin master
AFTER=$(git rev-parse HEAD)
if [ "$BEFORE" = "$AFTER" ]; then exit 0; fi

cd Order_On_Campus_backend && mvn clean package -DskipTests -q
cd ../Order_On_Campus_fronted && npm install --silent && npx vite build --outDir ../Order_On_Campus_backend/src/main/resources/static
kill $(lsof -t -i:8099) 2>/dev/null
cd ../Order_On_Campus_backend && nohup java -jar target/*.jar > /opt/logs/app.log 2>&1 &
```

```bash
# 每 3 分钟检查一次
crontab -e
# 添加: */3 * * * * bash /opt/deploy.sh >> /opt/logs/deploy.log 2>&1
```

### 5.2 Docker 更新

```bash
# 直接 docker-compose 重建
git pull
docker-compose down
docker-compose build --no-cache
docker-compose up -d
```

---

## 六、运维命令

### 6.1 日志

```bash
# Docker
docker-compose logs -f --tail=100 backend

# 手动部署
tail -f /var/log/order_on_campus/app.log

# 查看 Java 进程
ps aux | grep java
```

### 6.2 健康检查

```bash
# 后端
curl http://localhost:8099/api/v1/auth/me

# 数据库
docker exec ooc-mysql mysqladmin ping -u root -p

# Redis
docker exec ooc-redis redis-cli -a <密码> ping
```

### 6.3 重启服务

```bash
# Docker
docker-compose restart backend

# systemd
sudo systemctl restart order-campus

# 直接进程
kill $(lsof -t -i:8099) && java -jar ... &
```

---

## 七、常见问题

### 端口被占用

```bash
lsof -i :8099
kill <PID>
```

### 数据库连接失败

```bash
# 检查 MySQL 是否运行
docker ps | grep mysql
# 测试连接
mysql -h<host> -P<port> -u<user> -p<password> -e "SELECT 1"
```

### WebSocket 连接失败

检查 Nginx 的 `/ws/` 代理配置，确保 `Upgrade` 和 `Connection` 头正确传递。

### Docker 容器启动失败

```bash
docker-compose logs <服务名>
docker-compose down && docker-compose up -d
```
