# B2C 电商平台 Master Implementation Plan

> **For agentic workers:** 本项目拆分为 7 个 Phase 子计划。每个 Phase 产出独立可运行的软件。按顺序执行。

**Goal:** 构建完整 B2C 电商平台，涵盖 10 个功能模块，作为面试作品集。

**Architecture:** Spring Boot 3 单体应用，package 模块化。前端 Vue 3 + Element Plus。MySQL + Redis + Elasticsearch + RabbitMQ + MinIO，Docker Compose 一键部署。

**Tech Stack:** Spring Boot 3, MyBatis-Plus 3.5, Spring Security + JWT, MySQL 8, Redis 7, Elasticsearch 8, RabbitMQ 3, MinIO, Docker Compose, Knife4j 4, Vue 3 + Element Plus + Pinia + Axios

**Project Root:** `D:\AppCode\langchain\ecommerce-platform`

---

## Phase 计划总览

| Phase | 内容 | 周期 | 详细计划文件 |
|-------|------|------|-------------|
| Phase 1 | 项目搭建 + 用户系统 + Spring Security | 第 1 周 | `2026-06-01-phase1-setup-users.md` |
| Phase 2 | 商品管理（分类 + CRUD + SKU + MinIO） | 第 2 周 | `2026-06-01-phase2-products.md` |
| Phase 3 | 购物车 + 订单系统 | 第 3 周 | `2026-06-01-phase3-cart-order.md` |
| Phase 4 | 后台管理 + 数据仪表盘 | 第 4 周 | `2026-06-01-phase4-admin.md` |
| Phase 5 | 秒杀系统 | 第 5 周 | `2026-06-01-phase5-seckill.md` |
| Phase 6 | 搜索服务（Elasticsearch） | 第 6 周 | `2026-06-01-phase6-search.md` |
| Phase 7 | 通知 + 支付完善 + 数据统计 | 第 7 周 | `2026-06-01-phase7-notification-payment-stats.md` |
| Phase 8 | 联调测试 + 文档完善 | 第 8 周 | `2026-06-01-phase8-integration.md` |

---

## Phase 1: 项目搭建 + 用户系统 + Spring Security（第 1 周）

**详细计划:** `2026-06-01-phase1-setup-users.md`

产出：Spring Boot 项目骨架，Docker Compose 基础设施，用户注册/登录/JWT 认证，收货地址 CRUD。

### Task 概览

1. **数据库初始化** — 创建 schema.sql（user, user_address 表），docker-compose.yml（MySQL + Redis）
2. **Spring Boot 项目搭建** — pom.xml 依赖，Application.java，application.yml，基础包结构
3. **统一响应 + 异常处理** — Result<T>，GlobalExceptionHandler，BizException
4. **用户实体 + Mapper** — User entity，UserMapper，MyBatis-Plus 配置
5. **用户注册** — AuthService.register()，密码 BCrypt 加密，用户名唯一校验
6. **JWT 工具** — JwtUtil（生成/验证 token），RefreshToken
7. **Spring Security 配置** — SecurityConfig，JwtAuthenticationFilter，UserDetailsService
8. **用户登录** — AuthController.login()，返回 JWT token
9. **用户信息管理** — UserController（获取/修改个人信息，上传头像）
10. **收货地址 CRUD** — UserAddress entity/mapper/service/controller，默认地址逻辑

---

## Phase 2: 商品管理（第 2 周）

产出：多级商品分类，商品 CRUD，SKU 管理，MinIO 图片上传，前台商品浏览。

### Task 概览

1. **数据库扩展** — category, product, product_sku 表，system_config 表
2. **MinIO 配置** — MinIOConfig，MinioService（上传/删除/获取 URL）
3. **分类管理** — Category entity/mapper/service，树形结构查询，Admin CRUD
4. **商品管理** — Product entity/mapper/service，CRUD + 上下架，SKU 关联
5. **SKU 管理** — ProductSku entity/mapper/service，多规格管理
6. **商品上传图片** — MinioService 集成，主图 + 轮播图
7. **前台商品接口** — 商品列表（分页/分类筛选），商品详情（含 SKU 列表）

---

## Phase 3: 购物车 + 订单系统（第 3 周）

产出：完整购物车操作，订单创建→支付→发货完整流程，订单状态机。

### Task 概览

1. **数据库扩展** — cart_item, orders, order_item, payment_record 表
2. **购物车** — CartItem entity/mapper/service/controller，添加/修改/删除/选中
3. **订单号生成** — OrderNoGenerator
4. **创建订单** — 从购物车结算，扣减 SKU 库存，订单快照（地址+商品），创建 OrderItem
5. **取消订单** — 库存恢复，状态变更
6. **支付模拟** — PaymentService.createPayment()，模拟回调，幂等处理
7. **订单发货/完成** — 状态流转逻辑
8. **订单查询** — 列表（按状态筛选）+ 详情

---

## Phase 4: 后台管理（第 4 周）

产出：管理后台（商品/订单/用户管理），数据仪表盘。

### Task 概览

1. **RBAC 角色扩展** — USER / ADMIN 角色权限，@AdminOnly 注解 + AOP
2. **后台商品管理** — AdminProductController（CRUD + 上下架 + 批量操作）
3. **后台订单管理** — AdminOrderController（查看/发货/退款处理）
4. **后台用户管理** — AdminUserController（查看/禁用/启用）
5. **数据统计** — StatisticsService（销售额趋势、商品排行、用户趋势、订单分布）
6. **仪表盘接口** — DashboardController 聚合统计数据

---

## Phase 5: 秒杀系统（第 5 周）

产出：秒杀商品发布，Redis 预扣减库存，令牌桶限流，MQ 异步下单，防重复。

### Task 概览

1. **数据库扩展** — seckill_product, seckill_order 表
2. **秒杀商品管理** — SeckillProduct entity/mapper/service，后台发布秒杀
3. **Redis 库存预热** — 秒杀开始前加载库存到 Redis
4. **Redis Lua 原子扣减** — 限流 + 库存扣减原子操作
5. **防重复下单** — Redis SETNX 一人一单
6. **RabbitMQ 异步下单** — 扣减成功后发 MQ，消费者异步创建订单
7. **秒杀结果** — SeckillController（下单/查询结果）

---

## Phase 6: 搜索服务（第 6 周）

产出：Elasticsearch 商品索引，中文分词搜索，搜索建议，多条件筛选。

### Task 概览

1. **Elasticsearch 配置** — ESConfig，docker-compose 添加 ES + ik 分词器
2. **ProductDocument** — 索引映射定义
3. **数据同步** — 商品 CRUD 时同步 ES（事件/MQ）
4. **搜索服务** — SearchService（全文检索 + 建议补全 + 多条件筛选）
5. **搜索接口** — SearchController

---

## Phase 7: 通知 + 支付完善 + 数据统计（第 7 周）

产出：站内通知系统，WebSocket 实时推送，支付超时自动取消，完善数据统计。

### Task 概览

1. **数据库扩展** — notification 表
2. **站内通知** — Notification entity/mapper/service/controller
3. **WebSocket 推送** — WebSocketConfig，NotificationWebSocketHandler
4. **支付超时取消** — 定时任务扫描未支付订单，延迟队列方案
5. **订单事件通知** — 订单状态变更时自动发送通知
6. **数据统计完善** — 销售额趋势图表数据、商品销量排行、用户注册趋势

---

## Phase 8: 联调测试 + 文档完善（第 8 周）

产出：前后端联调，Bug 修复，接口文档完善，部署文档。

### Task 概览

1. **前端联调** — Vue 3 前端与后端接口联调
2. **端到端测试** — 完整用户流程测试（注册→浏览→购物车→下单→支付→收货）
3. **性能测试** — 秒杀接口压力测试（JMeter），验证限流和库存扣减
4. **Bug 修复** — 修联调中发现的问题
5. **API 文档** — Knife4j 接口文档完善
6. **部署文档** — Docker Compose 部署指南，README

---

## 执行顺序

从 **Phase 1** 开始。完成 Phase 1 后，按顺序推进 Phase 2-8。每个 Phase 结束后做一次验收（手动测试核心功能）。

每个 Phase 的详细计划在对应的 plan 文件中，包含完整的代码、测试和 commit 步骤。
