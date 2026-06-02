# B2C 电商平台前端 - 总览路线图

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 为已完成的后端 B2C 电商平台搭建完整的前端应用，覆盖用户端（商品浏览、购物车、订单、秒杀、通知）和管理端（商品管理、订单管理、用户管理、数据仪表盘、秒杀管理）。

**Architecture:** Vue 3 + TypeScript + Vite SPA 应用，使用 Pinia 管理全局状态（用户、购物车），Axios 封装统一请求层（JWT 自动刷新、401 拦截），Element Plus 提供企业级 UI 组件，Vue Router 管理路由（用户端 + 管理端布局分离），ECharts 渲染管理端图表。

**Tech Stack:** Vue 3.4 + TypeScript 5 + Vite 5 + Element Plus 2.7 + Pinia 2 + Vue Router 4 + Axios 1 + ECharts 5

---

## 总体架构

```
frontend/
  src/
    api/                    # Axios 请求层（按模块拆分）
      request.ts            # Axios 实例、拦截器、JWT 刷新
      auth.ts               # 登录、注册
      user.ts               # 用户信息、地址
      product.ts            # 商品、分类
      cart.ts               # 购物车
      order.ts              # 订单、支付
      search.ts             # 搜索
      seckill.ts            # 秒杀
      notification.ts       # 通知
      admin/
        dashboard.ts        # 仪表盘
        product.ts          # 商品管理
        order.ts            # 订单管理
        user.ts             # 用户管理
        seckill.ts          # 秒杀管理
        category.ts         # 分类管理
        upload.ts           # 图片上传
    stores/                  # Pinia 状态管理
      user.ts               # 用户登录态、token、信息
      cart.ts               # 购物车数量徽标
      notification.ts       # 未读消息数、WebSocket 连接
    router/
      index.ts              # 路由配置
      guards.ts             # 导航守卫（登录态检查、管理员权限）
    layouts/
      DefaultLayout.vue     # 用户端布局（Header + Footer + 侧边分类）
      AdminLayout.vue       # 管理端布局（侧边栏 + 顶栏）
    views/
      auth/                 # 登录、注册
      home/                 # 首页
      product/              # 商品列表、商品详情
      search/               # 搜索结果
      cart/                 # 购物车
      order/                # 下单、订单列表、订单详情
      user/                 # 个人中心、地址管理
      seckill/              # 秒杀列表、秒杀详情
      notification/         # 通知列表
      admin/                # 管理端所有页面
    components/             # 可复用组件
      ProductCard.vue       # 商品卡片
      CategoryNav.vue       # 分类导航
      SearchBar.vue         # 搜索栏
      AddressForm.vue       # 地址表单
      OrderStatusTag.vue    # 订单状态标签
    utils/
      format.ts             # 格式化工具（价格、时间）
      websocket.ts          # WebSocket 客户端
    types/
      api.ts                # 后端响应类型定义
    assets/
      styles/
        global.css          # 全局样式
    App.vue
    main.ts
  index.html
  vite.config.ts
  tsconfig.json
  package.json
  .env.development          # VITE_API_BASE_URL=http://localhost:8080
```

## API 响应约定

所有后端接口返回统一格式：

```typescript
interface Result<T> {
  code: number       // 200=成功, 400=参数错误, 401=未认证, 500=服务器错误
  message: string
  data: T
}

interface PageResult<T> {
  records: T[]
  total: number
  current: number
  size: number
}
```

---

## Phase 划分

| Phase | 内容 | 页面数 | 依赖 |
|-------|------|--------|------|
| **Phase 1** | 项目脚手架 + 基础设施 + 登录注册 | 2 | 无 |
| **Phase 2** | 商品浏览 + 分类导航 + 搜索 | 3 | Phase 1 |
| **Phase 3** | 购物车 + 下单 + 支付 + 订单管理 | 5 | Phase 2 |
| **Phase 4** | 个人中心 + 地址管理 + 通知 (WebSocket) | 3 | Phase 3 |
| **Phase 5** | 秒杀模块 | 2 | Phase 3 |
| **Phase 6** | 管理端：仪表盘 + 商品管理 + 分类管理 | 5 | Phase 1 |
| **Phase 7** | 管理端：订单管理 + 用户管理 + 秒杀管理 | 4 | Phase 6 |

每个 Phase 的详细实现计划在独立文件中：

| 文件 | 状态 | 内容 |
|------|------|------|
| `2026-06-02-frontend-master.md` | 本文件 | 总览路线图 |
| `2026-06-02-frontend-phase1-setup.md` | 📋 待实现 | 项目脚手架 + 基础设施 + 登录注册 |
| `2026-06-02-frontend-phase2-products.md` | 📋 待实现 | 商品浏览 + 分类导航 + 搜索 |
| `2026-06-02-frontend-phase3-cart-order.md` | 📋 待实现 | 购物车 + 下单 + 支付 + 订单管理 |
| `2026-06-02-frontend-phase4-user-notification.md` | 📋 待实现 | 个人中心 + 地址管理 + 通知 (WebSocket) |
| `2026-06-02-frontend-phase5-seckill.md` | 📋 待实现 | 秒杀模块 |
| `2026-06-02-frontend-phase6-admin-dashboard.md` | 📋 待实现 | 管理端：仪表盘 + 商品管理 + 分类管理 |
| `2026-06-02-frontend-phase7-admin-management.md` | 📋 待实现 | 管理端：订单管理 + 用户管理 + 秒杀管理 |

---

## 后端 API 速查（66 个接口）

### 公开接口（无需 Token）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/register` | 用户注册 |
| POST | `/api/auth/login` | 用户登录 |
| GET | `/api/categories/tree` | 分类树 |
| GET | `/api/products?page=1&size=10` | 商品列表（分页） |
| GET | `/api/products/{id}` | 商品详情（含 SKU） |
| GET | `/api/search?keyword=手机&page=1&size=20` | 搜索 |
| GET | `/api/search/suggest?keyword=手` | 搜索建议 |
| GET | `/api/seckill/list` | 秒杀列表 |

### 用户接口（Bearer Token）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/user/info` | 用户信息 |
| PUT | `/api/user/info` | 修改用户信息 |
| GET | `/api/addresses` | 地址列表 |
| GET | `/api/addresses/default` | 默认地址 |
| POST | `/api/addresses` | 新增地址 |
| PUT | `/api/addresses/{id}` | 修改地址 |
| DELETE | `/api/addresses/{id}` | 删除地址 |
| GET | `/api/cart` | 购物车列表 |
| POST | `/api/cart` | 添加购物车 `{productId, skuId, quantity}` |
| PUT | `/api/cart/{id}` | 修改购物车 `{quantity, checked}` |
| DELETE | `/api/cart` | 删除购物车 `[id1, id2]` |
| PUT | `/api/cart/checkAll?checked=1` | 全选/全不选 |
| POST | `/api/orders` | 创建订单 `{cartItemIds, addressId, remark}` |
| GET | `/api/orders?status=0&page=1&size=10` | 订单列表 |
| GET | `/api/orders/{id}` | 订单详情 |
| PUT | `/api/orders/{id}/cancel` | 取消订单 |
| PUT | `/api/orders/{id}/complete` | 确认收货 |
| POST | `/api/payment` | 创建支付 `{orderId, paymentMethod}` |
| POST | `/api/seckill/{id}` | 执行秒杀 |
| GET | `/api/seckill/result/{id}` | 秒杀结果 |
| GET | `/api/notifications?pageNum=1&pageSize=10` | 通知列表 |
| GET | `/api/notifications/unread-count` | 未读数 |
| PUT | `/api/notifications/{id}/read` | 标记已读 |
| PUT | `/api/notifications/read-all` | 全部已读 |
| WS | `/ws/notifications?userId={id}` | WebSocket 实时通知 |

### 管理员接口（ADMIN 角色）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/admin/dashboard/overview` | 仪表盘概览 |
| GET | `/api/admin/dashboard/sales-trend?days=7` | 销售趋势 |
| GET | `/api/admin/dashboard/top-products?limit=10` | 商品排行 |
| GET | `/api/admin/dashboard/order-status` | 订单状态分布 |
| GET | `/api/admin/dashboard/user-registration-trend?days=7` | 用户注册趋势 |
| GET | `/api/admin/products?pageNum=1&pageSize=10` | 商品分页 |
| POST | `/api/admin/products` | 创建商品 |
| PUT | `/api/admin/products/{id}` | 修改商品 |
| PUT | `/api/admin/products/{id}/status` | 上下架 `{status: 0/1}` |
| DELETE | `/api/admin/products/{id}` | 删除商品 |
| POST | `/api/admin/products/upload` | 上传图片 (multipart) |
| GET | `/api/admin/orders?pageNum=1&pageSize=10` | 订单分页 |
| GET | `/api/admin/orders/{id}` | 订单详情 |
| GET | `/api/admin/orders/{id}/items` | 订单项 |
| PUT | `/api/admin/orders/{id}/ship` | 发货 |
| PUT | `/api/admin/orders/{id}/refund` | 退款 |
| GET | `/api/admin/users?pageNum=1&pageSize=10` | 用户分页 |
| GET | `/api/admin/users/{id}` | 用户详情 |
| PUT | `/api/admin/users/{id}/status` | 启用/禁用 `{status: 0/1}` |
| GET | `/api/admin/seckill` | 秒杀列表 |
| POST | `/api/admin/seckill` | 创建秒杀活动 |
| PUT | `/api/admin/seckill/{id}` | 修改秒杀活动 |
| PUT | `/api/admin/seckill/{id}/status` | 修改秒杀状态 `{status: 0/1/2}` |
| DELETE | `/api/admin/seckill/{id}` | 删除秒杀活动 |
| GET | `/api/categories/list` | 分类平铺列表 |
| POST | `/api/categories` | 创建分类 |
| PUT | `/api/categories/{id}` | 修改分类 |
| DELETE | `/api/categories/{id}` | 删除分类 |
| PUT | `/api/categories/{id}/status?status=1` | 启用/禁用分类 |

### 数据模型关键字段

**订单状态映射:**

| status | statusText | 颜色 |
|--------|------------|------|
| 0 | 待支付 | warning (橙) |
| 1 | 已支付 | primary (蓝) |
| 2 | 待发货 | info (灰蓝) |
| 3 | 已发货 | primary (蓝) |
| 4 | 已完成 | success (绿) |
| 5 | 已取消 | info (灰) |
| 6 | 退款中 | warning (橙) |
| 7 | 已退款 | success (绿) |

**用户角色:** `USER` / `ADMIN`

---

## 环境要求

| 组件 | 版本 | 说明 |
|------|------|------|
| Node.js | 18+ | 前端运行时 |
| npm/pnpm | 最新 | 包管理器 |
| 后端服务 | 8080 | Spring Boot 必须运行中 |
| MySQL/Redis/RabbitMQ/ES/MinIO | Docker | 后端依赖的基础设施 |

## 快速启动（Phase 1 完成后）

```bash
cd frontend
npm install
npm run dev
# 浏览器打开 http://localhost:5173
```

---

## 前端导航结构

### 用户端

```
/                        → 首页（推荐商品 + 秒杀入口）
/login                   → 登录
/register                → 注册
/products                → 商品列表（分页 + 筛选）
/products/:id             → 商品详情
/search?keyword=手机     → 搜索结果
/cart                    → 购物车
/order/checkout           → 确认下单（选地址 + 备注）
/orders                   → 我的订单
/orders/:id               → 订单详情
/user/profile             → 个人信息
/user/addresses           → 地址管理
/seckill                  → 秒杀专区
/notifications            → 通知列表
```

### 管理端

```
/admin                    → 仪表盘（默认页）
/admin/products           → 商品管理
/admin/products/create    → 创建商品
/admin/products/edit/:id   → 编辑商品
/admin/orders             → 订单管理
/admin/users              → 用户管理
/admin/seckill            → 秒杀管理
/admin/categories         → 分类管理
```
