# 项目恢复指南

> 关闭对话后，打开新对话，把这个文件的内容告诉新对话，即可快速恢复工作状态。

---

## 一、当前进度

- **Phase 1** ✅ 已完成（用户系统 + Spring Security + JWT + 收货地址）
- **Phase 2** ✅ 已完成（商品分类 + 商品CRUD + SKU管理 + MinIO图片上传）
- **Phase 3** ✅ 已完成（购物车CRUD + 订单系统 + 支付模拟 + 订单状态机）
- **Phase 4** ✅ 已完成（后台管理 @AdminOnly AOP + 商品/订单/用户管理 + 数据仪表盘统计）
- **Phase 5** ✅ 已完成（秒杀系统 + Redis Lua原子扣减 + Guava限流 + RabbitMQ异步下单 + 死信队列 + 库存预热）
- **Phase 6** ✅ 已完成（Elasticsearch 搜索 + 全文搜索 + 搜索建议 + 高亮 + Spring Event 异步同步）
- **Phase 7** ✅ 已完成（站内通知 + WebSocket实时推送 + 订单事件 + 支付超时自动取消 + @EnableScheduling）
- **Phase 8** ✅ 已完成（集成测试 + Swagger注解 + README + 部署指南）

实现计划文件在：`D:\AppCode\langchain\ecommerce-platform\docs\superpowers\plans\`

| 文件 | 状态 | 内容 |
|------|------|------|
| `2026-06-01-ecommerce-master.md` | 总览 | 8 个 Phase 路线图 |
| `2026-06-01-phase1-setup-users.md` | ✅ 已完成 | 项目搭建 + 用户系统 |
| `2026-06-01-phase2-products.md` | ✅ 已完成 | 商品管理（分类 + CRUD + SKU + MinIO） |
| `2026-06-01-phase3-cart-order.md` | ✅ 已完成 | 购物车 + 订单 + 支付 |
| `2026-06-01-phase4-admin.md` | ✅ 已完成 | 后台管理 + 数据仪表盘 |
| `2026-06-01-phase5-seckill.md` | ✅ 已完成 | 秒杀系统 |
| `2026-06-01-phase6-search.md` | ✅ 已完成 | Elasticsearch 搜索 |
| `2026-06-01-phase7-notification-payment-stats.md` | ✅ 已完成 | 通知 + WebSocket + 支付超时 |
| `2026-06-01-phase8-integration.md` | ✅ 已完成 | 联调测试 + 文档 |

**🎉 项目全部 8 个 Phase 开发完成！**

---

## 二、环境启动步骤

打开终端，按顺序执行以下命令：

### 1. 启动 Docker 容器（MySQL + Redis + MinIO）

```bash
cd D:/AppCode/langchain/ecommerce-platform
docker-compose up -d
```

验证容器运行：
```bash
docker ps
```

应该看到五个容器：
- `ecommerce-mysql`（端口 3306）
- `ecommerce-redis`（端口 6379）
- `ecommerce-minio`（端口 9000/9001）
- `ecommerce-rabbitmq`（端口 5672/15672）
- `ecommerce-elasticsearch`（端口 9200/9300）

### 2. 验证数据库连接

```bash
docker exec ecommerce-mysql mysql -uroot -proot123456 -e "USE ecommerce; SHOW TABLES;"
```

应该看到 12 张表：`user`、`user_address`、`category`、`product`、`product_sku`、`cart_item`、`orders`、`order_item`、`payment_record`、`seckill_product`、`seckill_order`、`notification`。

### 3. 编译后端项目

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn compile -q
```

无输出即编译成功。

### 4. 运行测试

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn test -q
```

应该输出 `Tests run: 52, Failures: 0, Errors: 0, Skipped: 0`，`BUILD SUCCESS`。

### 5. 启动后端服务

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn spring-boot:run
```

等待出现 `Started Application in X.XXX seconds` 日志。

### 6. 验证服务正常运行

打开新的终端窗口：

```bash
# 注册测试用户
curl -s -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"123456","email":"test@test.com"}'

# 登录获取 Token
curl -s -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"123456"}'

# 用返回的 accessToken 访问受保护接口（替换下面的 <token>）
curl -s http://localhost:8080/api/user/info \
  -H "Authorization: Bearer <token>"

# 测试分类树（公开接口）
curl -s http://localhost:8080/api/categories/tree

# 测试商品列表（公开接口）
curl -s "http://localhost:8080/api/products?pageNum=1&pageSize=5"
```

### 7. 查看 API 文档

浏览器打开：`http://localhost:8080/doc.html`

---

## 三、项目结构

```
D:\AppCode\langchain\ecommerce-platform\
├── docker-compose.yml              # MySQL 8 + Redis 7 + MinIO
├── sql/
│   └── schema.sql                  # 数据库建表语句（5张表 + 示例数据）
├── backend/
│   ├── pom.xml                     # Maven 依赖
│   └── src/main/java/com/ecommerce/
│       ├── Application.java        # 启动类
│       ├── common/
│       │   ├── config/             # SecurityConfig, RedisConfig, MyBatisPlusConfig, Knife4jConfig, MinioConfig
│       │   ├── service/             # MinioService（图片上传/删除）
│       │   ├── handler/            # JsonTypeHandler（MyBatis-Plus JSON TypeHandler）
│       │   ├── annotation/         # AdminOnly
│       │   ├── aspect/             # AdminAspect（AOP 权限校验）
│       │   ├── exception/          # BizException, GlobalExceptionHandler
│       │   └── result/             # Result<T>, PageResult<T>
│       ├── auth/                   # 认证模块
│       │   ├── controller/         # AuthController
│       │   ├── service/            # AuthService, JwtTokenService
│       │   └── dto/                # RegisterRequest, LoginRequest, LoginResponse
│       ├── user/                   # 用户模块
│       │   ├── controller/         # UserController, AddressController
│       │   ├── service/            # UserService, AddressService
│       │   ├── mapper/             # UserMapper, UserAddressMapper
│       │   ├── entity/             # User, UserAddress
│       │   └── dto/                # UpdateUserRequest, AddressRequest
│       ├── security/               # Spring Security
│       │   ├── SecurityUserDetails.java
│       │   ├── UserDetailsServiceImpl.java
│       │   └── JwtAuthenticationFilter.java
│       ├── category/               # 分类模块 ✅
│       │   ├── entity/             # Category
│       │   ├── mapper/             # CategoryMapper
│       │   ├── service/            # CategoryService（树形结构）
│       │   ├── controller/         # CategoryController
│       │   └── dto/                # CategoryRequest, CategoryTreeResponse
│       ├── product/                # 商品模块 ✅
│       │   ├── entity/             # Product, ProductSku
│       │   ├── mapper/             # ProductMapper, ProductSkuMapper
│       │   ├── service/            # ProductService, ProductSkuService
│       │   ├── controller/         # ProductController（公开）, AdminProductController（管理）
│       │   └── dto/                # ProductListRequest, ProductDetailResponse, SkuItem, ProductCreateRequest, ProductUpdateRequest
│       ├── cart/                   # 购物车模块 ✅
│       │   ├── entity/             # CartItem
│       │   ├── mapper/             # CartMapper (+XML)
│       │   ├── service/            # CartService
│       │   ├── controller/         # CartController
│       │   └── dto/                # CartAddRequest, CartUpdateRequest, CartItemVO
│       ├── order/                  # 订单模块 ✅
│       │   ├── entity/             # Order, OrderItem, PaymentRecord
│       │   ├── mapper/             # OrderMapper, OrderItemMapper, PaymentRecordMapper
│       │   ├── service/            # OrderService, PaymentService
│       │   ├── controller/         # OrderController, PaymentController
│       │   ├── dto/                # CreateOrderRequest, OrderListVO, OrderDetailVO, PaymentRequest
│       │   └── util/               # OrderNoGenerator
│       ├── admin/                  # 后台管理模块 ✅
│       │   ├── controller/         # AdminProductController, AdminOrderController, AdminUserController, DashboardController
│       │   ├── service/            # AdminProductService, AdminOrderService, AdminUserService, StatisticsService
│       │   ├── mapper/             # StatisticsMapper
│       │   └── dto/                # Admin DTOs + Dashboard VOs
│       ├── seckill/                # 秒杀模块 ✅
│       │   ├── entity/             # SeckillProduct, SeckillOrder
│       │   ├── mapper/             # SeckillProductMapper, SeckillOrderMapper
│       │   ├── dto/                # SeckillProductRequest, SeckillOrderDTO, SeckillResultVO
│       │   ├── service/            # SeckillService, SeckillProductService, SeckillStockService
│       │   ├── consumer/           # SeckillOrderConsumer（RabbitMQ）
│       │   └── controller/         # SeckillController, SeckillAdminController
│       ├── search/                 # 搜索模块 ✅
│       │   ├── document/           # ProductDocument（ES 索引映射）
│       │   ├── repository/         # ProductEsRepository
│       │   ├── dto/                # SearchRequest, SearchResultVO, SuggestVO
│       │   ├── event/              # ProductChangeEvent
│       │   ├── service/            # SearchService, ProductSyncService
│       │   └── controller/         # SearchController
│       ├── notification/           # 通知模块 ✅
│       │   ├── entity/             # Notification
│       │   ├── mapper/             # NotificationMapper
│       │   ├── dto/                # NotificationVO, UnreadCountVO
│       │   ├── service/            # NotificationService
│       │   ├── event/              # OrderEvent, OrderEventPublisher
│       │   ├── util/               # NotificationHelper
│       │   ├── listener/           # NotificationEventListener
│       │   ├── controller/         # NotificationController
│       │   └── websocket/          # WebSocketSessionManager, NotificationWebSocketHandler
│       ├── order/task/             # PaymentTimeoutTask（支付超时自动取消）✅
│       ├── notification/           # （Phase 7）
│       └── admin/                  # （Phase 4）
└── docs/superpowers/plans/         # 全部实现计划
```

---

## 四、Git 状态

```bash
cd D:/AppCode/langchain/ecommerce-platform
git log --oneline
```

当前应有 24 个 commit，最新为 `feat: add PaymentService, PaymentController, OrderController with full order flow`。

---

## 五、如何让新对话继续开发

打开新对话后，发送以下内容：

---

复制以下这段话，直接发给新对话：

```

我在做一个 B2C 电商平台项目，项目在 D:\AppCode\langchain\ecommerce-platform。

当前进度：
- Phase 1 已完成（用户注册/登录/JWT认证/收货地址CRUD）
- Phase 2 已完成（商品分类/商品CRUD/SKU管理/MinIO图片上传）
- Phase 3 已完成（购物车CRUD/订单创建/支付模拟/订单状态机/库存扣减）
- Phase 4 已完成（后台管理@AdminOnly AOP/商品订单用户CRUD/数据仪表盘统计）
- Phase 5 已完成（秒杀系统/Redis Lua原子扣减/Guava限流/RabbitMQ异步下单/死信队列/库存预热）
- Phase 6 已完成（Elasticsearch搜索/全文搜索/搜索建议/高亮/Spring Event异步同步）
- Phase 7 已完成（站内通知/WebSocket实时推送/订单事件/支付超时自动取消）
- Phase 8 的详细实现计划已写好

环境：
- Docker Compose 启动 MySQL 8（端口3306, root/root123456, 数据库 ecommerce）、Redis 7（端口6379）、MinIO（端口9000/9001）、RabbitMQ 3.13（端口5672/15672, admin/admin123456）、Elasticsearch 8.12（端口9200/9300）
- Spring Boot 3.2.5 + MyBatis-Plus + Spring Security + JWT + MinIO + RabbitMQ + Elasticsearch
- Java 21, Maven 3.9.9

请先阅读恢复指南：
D:\AppCode\langchain\ecommerce-platform\docs\superpowers\plans\2026-06-01-resume-guide.md

然后阅读总览计划：
D:\AppCode\langchain\ecommerce-platform\docs\superpowers\plans\2026-06-01-ecommerce-master.md

接下来执行 Phase 8（联调测试 + 文档），详细计划在：
D:\AppCode\langchain\ecommerce-platform\docs\superpowers\plans\2026-06-01-phase8-integration.md

请用 subagent-driven-development 方式逐个 Task 执行。每完成一个 Phase 都需要更新恢复指南文件。

```

---

## 六、常用命令速查

```bash
# 启动 Docker（MySQL + Redis + MinIO）
cd D:/AppCode/langchain/ecommerce-platform && docker-compose up -d

# 停止 Docker
cd D:/AppCode/langchain/ecommerce-platform && docker-compose down

# 编译
cd D:/AppCode/langchain/ecommerce-platform/backend && mvn compile -q

# 运行全部测试
cd D:/AppCode/langchain/ecommerce-platform/backend && mvn test -q

# 启动服务
cd D:/AppCode/langchain/ecommerce-platform/backend && mvn spring-boot:run

# 查看 Git 日志
cd D:/AppCode/langchain/ecommerce-platform && git log --oneline

# 查看 Docker 容器状态
docker ps

# 连接 MySQL
docker exec -it ecommerce-mysql mysql -uroot -proot123456 ecommerce

# 连接 Redis
docker exec -it ecommerce-redis redis-cli

# MinIO 控制台
# 浏览器打开 http://localhost:9001 （账号 minioadmin/minioadmin）

# 查看 API 文档
# 浏览器打开 http://localhost:8080/doc.html
```

---

## 七、注意事项

1. **Docker 必须先启动** — 后端依赖 MySQL、Redis 和 MinIO，Docker 容器必须先 running
2. **端口占用** — 3306（MySQL）、6379（Redis）、8080（后端）、9000/9001（MinIO）、5672/15672（RabbitMQ）、9200/9300（Elasticsearch）不能被其他程序占用
3. **数据库数据持久化** — Docker volume 保存了数据，`docker-compose down` 不会删除数据
4. **如果要重置数据库** — `docker-compose down -v` 会删除 volumes（数据全部丢失），然后 `docker-compose up -d` 会重新建表
5. **MinIO bucket** — `ecommerce-images` bucket 已创建并设为公开下载，首次启动时会自动创建
6. **RabbitMQ 管理界面** — 浏览器打开 `http://localhost:15672`（账号 admin/admin123456）
7. **API 权限** — `/api/products/**`、`/api/categories/tree`、`/api/seckill/list` 是公开接口（无需 token），`/api/admin/**` 需要 ADMIN 角色

---

## 八、关闭程序

### 关闭后端服务

在后端运行 `mvn spring-boot:run` 的终端窗口中按 `Ctrl + C`。

或者用命令强制结束：
```bash
taskkill /F /IM java.exe
```

### 关闭 Docker 容器

```bash
cd D:/AppCode/langchain/ecommerce-platform
docker-compose down
```

- `docker-compose down` — 停止并删除容器，**保留数据**（下次 up -d 数据还在）
- `docker-compose down -v` — 停止并删除容器**和数据**（数据全部丢失）

### 完整关闭流程

```bash
# 1. 先停后端
taskkill /F /IM java.exe

# 2. 再停 Docker
cd D:/AppCode/langchain/ecommerce-platform && docker-compose down
```
