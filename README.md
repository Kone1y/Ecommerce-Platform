# B2C 电商平台

基于 Spring Boot 3 的全栈 B2C 电商平台，包含用户系统、商品管理、购物车、订单支付、管理后台、秒杀系统、Elasticsearch 搜索、WebSocket 通知等完整功能模块。

## 技术栈

### 后端
- **框架:** Spring Boot 3.2 + Spring Security 6
- **ORM:** MyBatis-Plus 3.5.5
- **数据库:** MySQL 8.0
- **缓存:** Redis 7（Session、秒杀库存、限流）
- **消息队列:** RabbitMQ 3.13（秒杀异步下单）
- **搜索引擎:** Elasticsearch 8 + Spring Data Elasticsearch
- **对象存储:** MinIO（商品图片）
- **API 文档:** Knife4j 4 (OpenAPI 3)
- **认证:** JWT (jjwt 0.12) + Spring Security
- **限流:** Guava RateLimiter（本地）+ Redis Lua（原子库存扣减）
- **构建工具:** Maven

### 基础设施
- **容器化:** Docker Compose
- **版本控制:** Git

## 架构图

```
                          +-----------------+
                          |   前端预留       |
                          +--------+--------+
                                   |
                          HTTP / WebSocket
                                   |
+----------+     +---------+------+--------+     +-----------+
| MinIO    |<----|  Spring Boot 3       |---->| MySQL 8   |
| 图片存储  |     |                      |     | 用户/商品/  |
+----------+     |  +----------------+  |     | 订单/秒杀   |
                 |  | Spring Security |  |     +-----------+
+----------+     |  | + JWT Filter   |  |
| Redis 7  |<----|  +----------------+  |     +-----------+
| 缓存/库存 |     |                      |---->| RabbitMQ  |
+----------+     |  +----------------+  |     | 异步下单   |
                 |  | Business Logic  |  |     +-----------+
+----------+     |  | - 用户系统      |  |
|Elasticsearch|<--|  | - 商品管理      |  |     +-----------+
| 全文搜索    |    |  | - 购物车/订单   |  |     | WebSocket |
+----------+     |  | - 秒杀系统      |--|---->| 实时通知   |
                 |  | - 搜索服务      |  |     +-----------+
                 |  | - 通知推送      |  |
                 |  +----------------+  |
                 +---------------------+
```

## 项目结构

```
ecommerce-platform/
  backend/                      # Spring Boot 后端
    src/main/java/com/ecommerce/
      Application.java          # 启动类
      auth/                      # 认证模块（注册/登录/JWT）
      user/                      # 用户模块（信息/地址）
      product/                   # 商品模块（分类/商品/SKU/MinIO）
      cart/                      # 购物车模块
      order/                     # 订单模块（订单/支付/状态机）
      admin/                     # 管理后台（统计/仪表盘）
      seckill/                   # 秒杀模块（Redis库存/MQ/限流）
      search/                    # 搜索模块（Elasticsearch）
      notification/              # 通知模块（站内通知/WebSocket）
      security/                  # Spring Security 配置
      common/                    # 公共模块（异常/统一响应/配置）
    src/main/resources/
      application.yml            # 应用配置
      lua/seckill.lua            # 秒杀 Redis Lua 脚本
      mapper/                    # MyBatis XML Mapper
  sql/
    schema.sql                  # 数据库建表脚本
  docker-compose.yml            # 基础设施编排
  docs/                         # 文档
  README.md                     # 本文件
  DEPLOY.md                     # 部署指南
```

## 快速开始

### 1. 启动基础设施

```bash
# 克隆项目
git clone <repository-url>
cd ecommerce-platform

# 启动所有服务
docker-compose up -d
```

等待服务启动（约 30 秒）。

### 2. 编译后端

```bash
cd backend
mvn clean package -DskipTests
```

### 3. 启动后端

```bash
cd backend
mvn spring-boot:run
```

### 4. 访问 API 文档

浏览器打开：**http://localhost:8080/doc.html**

### 5. 快速测试

```bash
# 注册
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"123456","email":"test@example.com"}'

# 登录
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"123456"}'
```

## 测试

```bash
cd backend

# 运行所有测试
mvn test

# 运行集成测试
mvn test -Dtest="*IntegrationTest"
```

## API 文档

| 模块 | Tag | 说明 |
|------|-----|------|
| 认证 | 认证接口 | 注册、登录 |
| 用户 | 用户接口 | 信息查询、修改 |
| 收货地址 | 收货地址接口 | 地址 CRUD |
| 商品 | 商品接口 | 分类树、商品列表、详情 |
| 商品管理 | 商品管理接口（管理员） | 商品上下架、CRUD |
| 购物车 | 购物车接口 | 添加、修改、删除、全选 |
| 订单 | 订单接口 | 创建、取消、确认收货、查询 |
| 支付 | 支付接口 | 创建支付、模拟回调 |
| 秒杀 | 秒杀接口 | 秒杀商品列表、秒杀下单、结果查询 |
| 秒杀管理 | 秒杀管理接口（管理员） | 创建、修改、删除秒杀活动 |
| 搜索 | 搜索接口 | 全文搜索、搜索建议 |
| 通知 | 通知接口 | 通知列表、WebSocket |

## License

MIT
