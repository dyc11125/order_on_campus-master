# ============================
# Build stage: compile Spring Boot jar
# ============================
FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /build

# 阿里云 Maven 镜像配置
COPY deploy/backend/settings.xml /root/.m2/settings.xml

# 先复制 pom.xml，利用 Docker 缓存下载依赖
COPY Order_On_Campus_backend/pom.xml .
RUN mvn dependency:go-offline -B || true

# 复制源码并打包
COPY Order_On_Campus_backend/src ./src
RUN mvn clean package -DskipTests

# ============================
# Runtime stage
# ============================
FROM eclipse-temurin:17-jre
WORKDIR /app

# 创建上传目录（由 docker-compose volume 持久化）
RUN mkdir -p /app/uploads

# 复制构建产物
COPY --from=builder /build/target/*.jar app.jar

EXPOSE 8099

# Spring Boot 配置通过 docker-compose 的环境变量注入
ENTRYPOINT ["java", "-jar", "app.jar"]
