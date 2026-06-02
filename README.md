# B2C 电商平台

基于 Spring Boot 3 + Vue 3 的全栈 B2C 电商平台，包含用户系统、商品管理、购物车、订单支付、管理后台、秒杀系统、Elasticsearch 搜索、WebSocket 通知等完整功能模块。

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

### 前端
- **框架:** Vue 3.4 + TypeScript 5
- **构建工具:** Vite 5
- **UI 组件库:** Element Plus 2.7
- **状态管理:** Pinia 2
- **路由:** Vue Router 4（导航守卫、权限控制）
- **HTTP 请求:** Axios 1.7（JWT 自动刷新、统一错误处理）
- **图表:** ECharts 5（管理端仪表盘）
- **实时通信:** 原生 WebSocket（通知推送 + 指数退避重连）

### 基础设施
- **容器化:** Docker Compose（MySQL、Redis、RabbitMQ、Elasticsearch、MinIO）
- **版本控制:** Git

## 架构图

```
+----------+     +---------+----------+     +-----------+
| 浏览器    |<===>| Vite Dev | Proxy    |===>|  Spring   |
| Vue 3    |     | Server   | :5173    |     | Boot 3    |
+----------+     +---------+----------+     | :8080     |
                                        |           |
                                        |           |
+----------+     +---------------------+|  +--------v--------+
| MinIO    |<----|  Spring Boot 3      ||  | MySQL 8        |
| 图片存储  |     |                     ||  | 用户/商品/      |
+----------+     |  +--------------+   ||  | 订单/秒杀       |
                 |  |Spring Security|   ||  +-----------+
+----------+     |  | + JWT Filter |   ||
| Redis 7  |<----|  +--------------+   ||  +-----------+
| 缓存/库存 |     |                     ||  | RabbitMQ      |
+----------+     |  +--------------+   ||  | 异步下单       |
                 |  |Business Logic|   ||  +-----------+
+----------+     |  | - 用户系统    |   ||
|Elasticsearch|<--|  | - 商品管理    |   ||  +-----------+
| 全文搜索    |    |  | - 购物车/订单 |   ||  | WebSocket    |
+----------+     |  | - 秒杀系统    |--||-->| 实时通知      |
                 |  | - 搜索服务    |   ||  +-----------+
                 |  | - 通知推送    |   ||
                 |  +--------------+   ||
                 +---------------------+
```

## 项目结构

```
ecommerce-platform/
  frontend/                    # Vue 3 前端
    src/
      api/                     # Axios 请求层
        request.ts              # Axios 实例 + JWT 拦截器
        auth.ts                 # 登录/注册
        product.ts              # 商品/分类
        cart.ts                 # 购物车
        order.ts                # 订单/支付
        address.ts              # 地址管理
        user.ts                 # 用户信息
        search.ts               # ES 搜索
        seckill.ts              # 秒杀
        notification.ts         # 通知
        admin/                  # 管理端 API
          dashboard.ts          # 仪表盘统计
          product.ts            # 商品管理
          category.ts           # 分类管理
          order.ts              # 订单管理
          user.ts               # 用户管理
          seckill.ts            # 秒杀管理
      stores/                   # Pinia 状态管理
        user.ts                 # 用户登录态
        cart.ts                 # 购物车
        notification.ts         # WebSocket 通知
      router/
        index.ts                # 路由配置（用户端 + 管理端）
        guards.ts               # 导航守卫（JWT 校验 + 角色权限）
      layouts/
        DefaultLayout.vue       # 用户端布局（顶栏 + 侧边分类 + 底部）
        AdminLayout.vue         # 管理端布局（侧边菜单 + 顶栏）
      views/
        auth/                   # 登录/注册
        home/                   # 首页（Banner + 推荐）
        product/                # 商品列表/详情
        search/                 # 搜索结果 + 搜索建议
        cart/                   # 购物车
        order/                  # 结算/订单列表/订单详情
        user/                   # 个人中心/地址管理
        seckill/                # 秒杀专区（倒计时 + 抢购）
        notification/           # 通知列表
        admin/                  # 管理端
          DashboardView.vue     # 仪表盘（ECharts 图表）
          ProductListView.vue   # 商品列表管理
          ProductFormView.vue   # 商品创建/编辑
          CategoryManageView.vue# 分类管理
          OrderManageView.vue   # 订单管理
          UserManageView.vue    # 用户管理
          SeckillManageView.vue # 秒杀管理
      components/               # 可复用组件
      utils/                    # 工具函数 + WebSocket 客户端
      types/                    # TypeScript 类型定义
    vite.config.ts              # Vite 配置 + proxy
    .env.development            # 开发环境变量
    package.json
  backend/                      # Spring Boot 后端
    src/main/java/com/ecommerce/
      Application.java          # 启动类
      auth/                     # 认证模块（注册/登录/JWT）
      user/                     # 用户模块（信息/地址）
      product/                  # 商品模块（分类/商品/SKU/MinIO）
      cart/                     # 购物车模块
      order/                    # 订单模块（订单/支付/状态机）
      admin/                    # 管理后台（统计/仪表盘）
      seckill/                  # 秒杀模块（Redis库存/MQ/限流）
      search/                   # 搜索模块（Elasticsearch）
      notification/             # 通知模块（站内通知/WebSocket）
      security/                 # Spring Security 配置
      common/                   # 公共模块（异常/统一响应/配置）
    src/main/resources/
      application.yml           # 应用配置
      lua/seckill.lua           # 秒杀 Redis Lua 脚本
      mapper/                   # MyBatis XML Mapper
  sql/
    schema.sql                  # 数据库建表脚本
  docker-compose.yml            # 基础设施编排
  docs/                         # 文档
  README.md                     # 本文件
```

## 功能模块

### 用户端
| 模块 | 功能 |
|------|------|
| 首页 | 轮播 Banner + 分类导航 + 商品推荐 |
| 商品浏览 | 分类筛选 + 商品列表（排序/价格区间）+ 商品详情（SKU 选择） |
| 搜索 | Elasticsearch 全文搜索 + 实时搜索建议 |
| 购物车 | 增删改查 + 全选/单选 + 数量调整 + 结算 |
| 下单/支付 | 地址选择 + 商品确认 + 模拟支付流程 |
| 订单管理 | 订单列表（状态 Tab）+ 订单详情 + 取消/确认收货 |
| 个人中心 | 查看编辑用户信息 |
| 地址管理 | 地址 CRUD + 设为默认 |
| 秒杀专区 | 秒杀商品列表 + 倒计时 + 库存进度 + 抢购 |
| 通知中心 | 实时 WebSocket 通知 + 未读数角标 + 标记已读 |

### 管理端
| 模块 | 功能 |
|------|------|
| 仪表盘 | 统计卡片 + 销售趋势图 + 订单状态饼图 + 用户注册趋势 + 热销商品排行 |
| 商品管理 | 商品列表（筛选/分页）+ 创建/编辑（图片上传 + 多 SKU）+ 上下架 |
| 分类管理 | 分类列表 + 创建/编辑 + 上下架 |
| 订单管理 | 订单列表（搜索/分页）+ 详情弹窗 + 发货/退款 |
| 用户管理 | 用户列表（搜索/分页）+ 详情 + 启用/禁用 |
| 秒杀管理 | 秒杀列表 + 创建/编辑 + 状态切换（未开始/进行中/已结束）+ 删除 |

## 快速开始

### 1. 启动基础设施

```bash
git clone https://github.com/Kone1y/Ecommerce-Platform.git
cd Ecommerce-Platform

docker-compose up -d
```

等待服务启动（约 30 秒），确保 5 个容器运行：MySQL、Redis、MinIO、RabbitMQ、Elasticsearch。

### 2. 启动后端

```bash
cd backend
mvn spring-boot:run
```

等待控制台输出 `Started Application`。

### 3. 启动前端

```bash
cd frontend
npm install
npm run dev
```

浏览器打开：**http://localhost:5173**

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

# 前端 TypeScript 类型检查
cd ../frontend
npx vue-tsc --noEmit
```

## API 文档

| 模块 | 说明 | 端点数 |
|------|------|--------|
| 认证 | 注册、登录、Token 刷新 | 3 |
| 用户 | 信息查询、修改 | 2 |
| 收货地址 | 地址 CRUD | 5 |
| 商品 | 分类树、商品列表、详情 | 3 |
| 商品管理 | 商品上下架、CRUD（管理员） | 5 |
| 分类管理 | 分类 CRUD + 状态切换（管理员） | 5 |
| 购物车 | 添加、修改、删除、全选 | 5 |
| 订单 | 创建、取消、确认收货、查询 | 5 |
| 支付 | 创建支付、模拟回调 | 2 |
| 秒杀 | 秒杀商品列表、秒杀下单、结果查询 | 3 |
| 秒杀管理 | 创建、修改、删除秒杀活动（管理员） | 5 |
| 搜索 | 全文搜索、搜索建议 | 2 |
| 通知 | 通知列表、未读数、标记已读 | 4 |
| 管理端 | 仪表盘统计、订单/用户管理（管理员） | 8 |

## License

MIT
