# 部署指南

本指南描述如何在开发环境和生产环境中部署 B2C 电商平台。

## 环境要求

| 组件 | 版本 | 用途 |
|------|------|------|
| JDK | 21+ | 后端运行时 |
| Maven | 3.9+ | 构建工具 |
| Docker + Compose | 2.0+ | 基础设施编排 |
| MySQL | 8.0 | 主数据库 |
| Redis | 7.x | 缓存 / 秒杀库存 |
| RabbitMQ | 3.13 | 消息队列（秒杀异步下单） |
| Elasticsearch | 8.x | 商品搜索（可选） |
| MinIO | 最新版 | 对象存储（可选，可用本地文件存储替代） |

---

## 开发环境部署

### 1. 克隆项目

```bash
git clone <repository-url>
cd ecommerce-platform
```

### 2. 启动 Docker 基础设施

```bash
docker-compose up -d
docker-compose ps
```

### 3. 数据库自动初始化

`docker-compose.yml` 中已配置 MySQL 自动执行 `sql/schema.sql`。手动验证：

```bash
docker exec ecommerce-mysql mysql -uroot -proot123456 -e "USE ecommerce; SHOW TABLES;"
```

### 4. 配置应用

编辑 `backend/src/main/resources/application.yml`，确认配置与 Docker Compose 一致。

### 5. 编译和运行

```bash
cd backend
mvn clean compile
mvn test
mvn clean package -DskipTests
mvn spring-boot:run
```

### 6. 验证部署

```bash
curl -s http://localhost:8080/api/categories/tree | head -20
# 浏览器打开 http://localhost:8080/doc.html
```

---

## 生产环境部署

### 1. 后端 Dockerfile

创建 `backend/Dockerfile`：

```dockerfile
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN apk add --no-cache maven && mvn clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /app/target/ecommerce-platform-1.0.0-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

### 2. 使用 .env 管理环境变量

```bash
cat > .env << EOF
MYSQL_ROOT_PASSWORD=your_secure_mysql_password
REDIS_PASSWORD=your_secure_redis_password
RABBITMQ_USER=admin
RABBITMQ_PASSWORD=your_secure_rmq_password
JWT_SECRET=your-very-long-and-secure-secret-key-at-least-256-bits
EOF
```

### 3. 构建和启动

```bash
docker-compose -f docker-compose.prod.yml --env-file .env up -d --build
docker-compose -f docker-compose.prod.yml logs -f app
```

### 4. 一键部署命令

```bash
# 开发环境
git clone <repository-url> && cd ecommerce-platform
docker-compose up -d
cd backend && mvn spring-boot:run

# 生产环境
git clone <repository-url> && cd ecommerce-platform
echo "MYSQL_ROOT_PASSWORD=xxx" > .env
echo "REDIS_PASSWORD=xxx" >> .env
echo "RABBITMQ_PASSWORD=xxx" >> .env
echo "JWT_SECRET=xxx" >> .env
docker-compose -f docker-compose.prod.yml --env-file .env up -d --build
```

---

## 环境变量说明

| 变量名 | 默认值 | 说明 |
|--------|--------|------|
| `MYSQL_ROOT_PASSWORD` | root123456 | MySQL root 密码 |
| `REDIS_PASSWORD` | (无) | Redis 密码（生产环境必须设置） |
| `RABBITMQ_USER` | admin | RabbitMQ 用户名 |
| `RABBITMQ_PASSWORD` | admin123456 | RabbitMQ 密码 |
| `JWT_SECRET` | (application.yml 中的值) | JWT 签名密钥（生产环境必须更改，至少 256 位） |
| `SERVER_PORT` | 8080 | 应用端口 |

---

## 常见问题

### MySQL 连接失败

```bash
docker ps | grep mysql
docker-compose logs mysql
docker exec ecommerce-mysql mysqladmin ping -uroot -proot123456
```

### Redis 连接失败

```bash
docker ps | grep redis
docker exec ecommerce-redis redis-cli ping
```

### RabbitMQ 连接失败

```bash
docker exec ecommerce-rabbitmq rabbitmqctl status
# 管理界面: http://localhost:15672 (admin/admin123456)
```

### Knife4j 文档页面 404

- 确认 `application.yml` 中 `knife4j.enable: true`
- 确认 `SecurityConfig` 中 Knife4j 路径已加入白名单

### JWT Token 无效或过期

- 检查请求头格式：`Authorization: Bearer <token>`
- 重新登录获取新 Token

### Maven 编译失败

```bash
cd backend
rm -rf target/
mvn clean compile
```

---

## 端口汇总

| 服务 | 端口 | 说明 |
|------|------|------|
| Spring Boot | 8080 | 后端 API |
| MySQL | 3306 | 数据库 |
| Redis | 6379 | 缓存 |
| RabbitMQ | 5672 / 15672 | AMQP / 管理界面 |
| Elasticsearch | 9200 / 9300 | HTTP / Transport |
| MinIO | 9000 / 9001 | API / Console |
| Knife4j | 8080/doc.html | API 文档 |
