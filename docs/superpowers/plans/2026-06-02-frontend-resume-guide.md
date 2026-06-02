# 前端项目恢复指南

> 关闭对话后，打开新对话，把这个文件的内容告诉新对话，即可快速恢复前端开发工作状态。

---

## 一、当前进度

- **Phase 1** ✅ 已完成（项目脚手架 + Element Plus + Pinia + Router + Axios + JWT + 双布局 + 登录注册）
- **Phase 2** ✅ 已完成（首页 + 商品列表/详情 + 分类导航 + ES 搜索 + 搜索建议 + 商品卡片组件）
- **Phase 3** 📋 购物车 + 下单 + 支付 + 订单管理
- **Phase 4** 📋 个人中心 + 地址管理 + 通知 (WebSocket)
- **Phase 5** 📋 秒杀模块
- **Phase 6** 📋 管理端：仪表盘 + 商品/分类管理
- **Phase 7** 📋 管理端：订单/用户/秒杀管理

实现计划文件在：`D:\AppCode\langchain\ecommerce-platform\docs\superpowers\plans\`

| 文件 | 状态 | 内容 |
|------|------|------|
| `2026-06-02-frontend-master.md` | ✅ 已完成 | 总览路线图（API 速查、导航结构） |
| `2026-06-02-frontend-phase1-setup.md` | ✅ 已完成 | 项目脚手架 + 基础设施 + 登录注册 |
| `2026-06-02-frontend-phase2-products.md` | ✅ 已完成 | 商品浏览 + 分类导航 + 搜索 |
| `2026-06-02-frontend-phase3-cart-order.md` | 📋 待实现 | 购物车 + 下单 + 支付 + 订单 |
| `2026-06-02-frontend-phase4-user-notification.md` | 📋 待实现 | 个人中心 + 地址 + 通知 |
| `2026-06-02-frontend-phase5-seckill.md` | 📋 待实现 | 秒杀模块 |
| `2026-06-02-frontend-phase6-admin-dashboard.md` | 📋 待实现 | 管理端仪表盘 + 商品/分类管理 |
| `2026-06-02-frontend-phase7-admin-management.md` | 📋 待实现 | 管理端订单/用户/秒杀管理 |

**下一步：执行 Phase 3（购物车 + 下单 + 支付 + 订单管理）**

---

## 二、环境启动步骤

### 1. 确保后端服务运行

```bash
cd D:/AppCode/langchain/ecommerce-platform
docker-compose up -d
docker ps
```

应该看到 5 个容器运行：mysql、redis、minio、rabbitmq、elasticsearch。

### 2. 启动后端

```bash
cd D:/AppCode/langchain/ecommerce-platform/backend
mvn spring-boot:run
```

等待 `Started Application` 日志。

### 3. 启动前端开发服务器

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend
npm run dev
```

浏览器打开：`http://localhost:5173`

---

## 三、技术栈

| 组件 | 版本 | 用途 |
|------|------|------|
| Node.js | 18+ | 运行时 |
| Vue | 3.4 | 前端框架 |
| TypeScript | 5.x | 类型系统 |
| Vite | 5.x | 构建工具 |
| Element Plus | 2.7 | UI 组件库 |
| Pinia | 2.x | 状态管理 |
| Vue Router | 4.x | 路由 |
| Axios | 1.7 | HTTP 请求 |
| ECharts | 5.x | 图表（Phase 6） |

---

## 四、项目结构

```
frontend/
  src/
    api/                    # Axios 请求层
      request.ts            # Axios 实例 + JWT 拦截器
      auth.ts               # 登录/注册
      product.ts            # 商品/分类
      cart.ts               # 购物车
      order.ts              # 订单/支付
      search.ts             # 搜索
      seckill.ts            # 秒杀
      notification.ts       # 通知
      admin/                # 管理端 API
    stores/                  # Pinia 状态管理
      user.ts               # 用户登录态
      cart.ts               # 购物车
      notification.ts       # 通知/WebSocket
    router/
      index.ts              # 路由配置
      guards.ts             # 导航守卫
    layouts/
      DefaultLayout.vue     # 用户端布局
      AdminLayout.vue       # 管理端布局
    views/
      auth/                 # 登录/注册
      home/                 # 首页
      product/              # 商品列表/详情
      search/               # 搜索结果
      cart/                 # 购物车
      order/                # 下单/订单列表/订单详情
      user/                 # 个人中心/地址管理
      seckill/              # 秒杀专区
      notification/         # 通知列表
      admin/                # 管理端所有页面
    components/             # 可复用组件
    utils/
      format.ts             # 格式化工具
      websocket.ts          # WebSocket 客户端
    types/
      api.ts                # 后端响应类型
    assets/styles/
      global.css            # 全局样式
  vite.config.ts
  .env.development
  package.json
```

---

## 五、后端 API 速查

后端服务运行在 `http://localhost:8080`，前端通过 Vite proxy 代理 `/api` 请求。

详细 API 列表见：`docs/superpowers/plans/2026-06-02-frontend-master.md`

---

## 六、如何让新对话继续开发

打开新对话后，发送以下内容：

---

```
我在做一个 B2C 电商平台的前端项目，项目在 D:\AppCode\langchain\ecommerce-platform/frontend。

当前进度：[根据上面的进度填写已完成/未完成的 Phase]

环境：
- 后端运行在 localhost:8080（Docker Compose: MySQL + Redis + RabbitMQ + ES + MinIO）
- 前端运行在 localhost:5173（Vite dev server）
- Vue 3 + TypeScript + Element Plus + Pinia + Vue Router + Axios

请先阅读前端恢复指南：
D:\AppCode\langchain\ecommerce-platform\docs\superpowers\plans\2026-06-02-frontend-resume-guide.md

然后阅读总览计划：
D:\AppCode\langchain\ecommerce-platform\docs\superpowers\plans\2026-06-02-frontend-master.md

接下来执行 Phase [N]（[Phase 内容]），详细计划在：
D:\AppCode\langchain\ecommerce-platform\docs\superpowers\plans\2026-06-02-frontend-phase[N]-[name].md

请用 subagent-driven-development 方式逐个 Task 执行。每完成一个 Phase 都需要更新恢复指南文件。
```

---

## 七、常用命令速查

```bash
# 启动后端
cd D:/AppCode/langchain/ecommerce-platform/backend && mvn spring-boot:run

# 启动前端
cd D:/AppCode/langchain/ecommerce-platform/frontend && npm run dev

# 停止后端
taskkill /F /IM java.exe

# 安装新依赖
cd D:/AppCode/langchain/ecommerce-platform/frontend && npm install <package>

# TypeScript 类型检查
cd D:/AppCode/langchain/ecommerce-platform/frontend && npx vue-tsc --noEmit

# 构建生产版本
cd D:/AppCode/langchain/ecommerce-platform/frontend && npm run build

# 查看 Git 日志
cd D:/AppCode/langchain/ecommerce-platform && git log --oneline
```
