# Frontend Phase 1: 项目脚手架 + 基础设施 + 登录注册 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 使用 Vite 创建 Vue 3 + TypeScript 前端项目，配置 Element Plus / Pinia / Vue Router / Axios，实现 JWT 认证（自动刷新 + 401 拦截），搭建 DefaultLayout 和 AdminLayout 双布局，完成登录注册页面。

**Architecture:** Vite SPA 项目。Axios 请求层封装 JWT 双 token 机制（access token 2h，refresh token 7d），401 时自动用 refresh token 换新 access token。Pinia `useUserStore` 管理登录态，Vue Router `beforeEach` 守卫控制页面权限。用户端和管理端各有独立 Layout 组件。

**Tech Stack:** Vue 3.4 + TypeScript 5 + Vite 5 + Element Plus 2.7 + Pinia 2 + Vue Router 4 + Axios 1.7

**Project Root:** `D:\AppCode\langchain\ecommerce-platform`
**Frontend Root:** `D:/AppCode/langchain/ecommerce-platform/frontend`
**Base URL (dev):** `http://localhost:8080`

**Prerequisites:** Node.js 18+ 已安装。后端服务运行在 8080 端口。

---

## 文件结构总览

```
ecommerce-platform/
  frontend/
    index.html
    package.json
    vite.config.ts
    tsconfig.json
    tsconfig.app.json
    tsconfig.node.json
    env.d.ts
    .env.development
    .env.production
    src/
      main.ts                        (new)
      App.vue                        (new)
      types/
        api.ts                       (new) — 全局类型定义
      api/
        request.ts                   (new) — Axios 实例 + 拦截器
        auth.ts                      (new) — 登录、注册 API
      stores/
        user.ts                      (new) — 用户状态 (Pinia)
      router/
        index.ts                     (new) — 路由配置
        guards.ts                    (new) — 导航守卫
      layouts/
        DefaultLayout.vue            (new) — 用户端布局
        AdminLayout.vue              (new) — 管理端布局
      views/
        auth/
          LoginView.vue              (new) — 登录页
          RegisterView.vue           (new) — 注册页
        home/
          HomeView.vue               (new) — 首页占位
      utils/
        format.ts                    (new) — 价格/时间格式化
      assets/
        styles/
          global.css                 (new) — 全局样式
  docs/superpowers/plans/
    2026-06-02-frontend-master.md   (existing)
```

---

### Task 1: 创建 Vite + Vue 3 + TypeScript 项目

- [ ] **Step 1: 使用 Vite 脚手架创建项目**

```bash
cd D:/AppCode/langchain/ecommerce-platform
npm create vite@latest frontend -- --template vue-ts
```

Expected: `Scaffolding project in D:/AppCode/langchain/ecommerce-platform/frontend... Done.`

- [ ] **Step 2: 进入项目安装基础依赖**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend
npm install
```

Expected: `added XXX packages in Xs`

- [ ] **Step 3: 安装 Element Plus + 图标库**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend
npm install element-plus @element-plus/icons-vue
```

- [ ] **Step 4: 安装 Pinia + Vue Router + Axios**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend
npm install pinia vue-router@4 axios
```

- [ ] **Step 5: 安装路径别名依赖（@ 指向 src）**

无需额外安装，Vite 5 + vue-ts 模板已内置 `@` 别名支持（通过 tsconfig 和 vite.config）。

- [ ] **Step 6: 清理脚手架默认文件**

删除 `src/components/HelloWorld.vue`、`src/style.css`、`src/assets/vue.svg`、`public/vite.svg`。

替换 `src/main.ts` 为空文件（后续 Task 中填充）。

替换 `src/App.vue` 为空文件（后续 Task 中填充）。

- [ ] **Step 7: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/
git commit -m "chore(frontend): scaffold Vue 3 + TypeScript + Vite project with Element Plus, Pinia, Router, Axios"
```

---

### Task 2: 配置 Vite + TypeScript + 环境变量

- [ ] **Step 1: 配置 vite.config.ts**

替换 `frontend/vite.config.ts`：

```typescript
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { resolve } from 'path'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': resolve(__dirname, 'src'),
    },
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      '/ws': {
        target: 'ws://localhost:8080',
        ws: true,
      },
    },
  },
})
```

- [ ] **Step 2: 配置环境变量文件**

创建 `frontend/.env.development`：

```
VITE_API_BASE_URL=http://localhost:8080
VITE_WS_URL=ws://localhost:8080
```

创建 `frontend/.env.production`：

```
VITE_API_BASE_URL=/api
VITE_WS_URL=/ws
```

- [ ] **Step 3: 更新 env.d.ts**

替换 `frontend/env.d.ts`：

```typescript
/// <reference types="vite/client" />

interface ImportMetaEnv {
  readonly VITE_API_BASE_URL: string
  readonly VITE_WS_URL: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
```

- [ ] **Step 4: 验证项目可编译**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend
npx vue-tsc --noEmit
```

Expected: 无错误。

- [ ] **Step 5: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/
git commit -m "chore(frontend): configure Vite proxy, env variables, and TypeScript paths"
```

---

### Task 3: 全局类型定义 + 工具函数

- [ ] **Step 1: 创建 API 类型定义**

创建 `frontend/src/types/api.ts`：

```typescript
/** 后端统一响应包装 */
export interface Result<T = any> {
  code: number
  message: string
  data: T
}

/** 分页响应 */
export interface PageResult<T> {
  records: T[]
  total: number
  current: number
  size: number
}

/** 用户 */
export interface User {
  id: number
  username: string
  email: string | null
  phone: string | null
  nickname: string | null
  avatar: string | null
  status: number
  role: string
  createTime: string
  updateTime: string
}

/** 登录请求 */
export interface LoginRequest {
  username: string
  password: string
}

/** 登录响应 */
export interface LoginResponse {
  accessToken: string
  refreshToken: string
  expiresIn: number
  username: string
  nickname: string | null
  role: string
}

/** 注册请求 */
export interface RegisterRequest {
  username: string
  password: string
  email?: string
  phone?: string
}

/** 修改用户信息 */
export interface UpdateUserRequest {
  nickname?: string
  email?: string
  phone?: string
  avatar?: string
}

/** 收货地址 */
export interface UserAddress {
  id: number
  userId: number
  receiverName: string
  phone: string
  province: string
  city: string
  district: string
  detail: string
  isDefault: number
  createTime: string
  updateTime: string
}

/** 地址请求 */
export interface AddressRequest {
  receiverName: string
  phone: string
  province: string
  city: string
  district: string
  detail: string
  isDefault?: number
}

/** 分类树 */
export interface CategoryTreeItem {
  id: number
  parentId: number
  name: string
  icon: string | null
  sort: number
  children: CategoryTreeItem[]
}

/** 商品 */
export interface Product {
  id: number
  name: string
  description: string
  categoryId: number
  mainImage: string | null
  images: string[]
  price: number
  status: number
  saleCount: number
  createTime: string
  updateTime: string
}

/** SKU 项 */
export interface SkuItem {
  id: number
  skuName: string
  price: number
  stock: number
  attributes: Record<string, string>
}

/** 商品详情 */
export interface ProductDetail extends Product {
  categoryName: string
  skuList: SkuItem[]
}

/** 购物车项 */
export interface CartItemVO {
  id: number
  productId: number
  skuId: number
  quantity: number
  checked: number
  productName: string
  productImage: string | null
  skuName: string
  skuPrice: number
  skuStock: number
  productStatus: number
  createTime: string
  updateTime: string
}

/** 订单 */
export interface Order {
  id: number
  orderNo: string
  userId: number
  totalAmount: number
  status: number
  payMethod: string | null
  payTime: string | null
  shippingTime: string | null
  finishTime: string | null
  addressSnapshot: any
  remark: string | null
  createTime: string
  updateTime: string
}

/** 订单列表项 */
export interface OrderListVO {
  id: number
  orderNo: string
  totalAmount: number
  status: number
  statusText: string
  createTime: string
}

/** 订单详情 */
export interface OrderDetailVO extends Order {
  statusText: string
  orderItems: OrderItemVO[]
}

/** 订单项 */
export interface OrderItemVO {
  id: number
  productId: number
  skuId: number
  productName: string
  productImage: string | null
  skuName: string
  quantity: number
  unitPrice: number
  totalPrice: number
}

/** 创建订单 */
export interface CreateOrderRequest {
  cartItemIds: number[]
  addressId: number
  remark?: string
}

/** 支付记录 */
export interface PaymentRecord {
  id: number
  orderId: number
  paymentNo: string
  paymentMethod: string
  amount: number
  status: number
  payTime: string | null
  createTime: string
}

/** 秒杀商品 */
export interface SeckillProduct {
  id: number
  productId: number
  skuId: number
  seckillPrice: number
  totalStock: number
  availableStock: number
  startTime: string
  endTime: string
  status: number
  createTime: string
}

/** 秒杀结果 */
export interface SeckillResultVO {
  seckillOrderId: number | null
  orderId: number | null
  status: number
  statusDesc: string
}

/** 搜索结果 */
export interface SearchResultVO {
  id: number
  name: string
  description: string
  categoryId: number
  categoryName: string
  mainImage: string | null
  price: number
  saleCount: number
  highlightName: string | null
}

/** 搜索建议 */
export interface SuggestVO {
  text: string
  productId: number
}

/** 通知 */
export interface NotificationVO {
  id: number
  title: string
  content: string
  type: string
  typeText: string
  isRead: number
  createTime: string
}

/** 仪表盘概览 */
export interface DashboardOverviewVO {
  totalUsers: number
  totalOrders: number
  totalSales: number
  todayOrders: number
  todaySales: number
}

/** 销售趋势 */
export interface SalesTrendVO {
  date: string
  orderCount: number
  salesAmount: number
}

/** 商品排行 */
export interface TopProductVO {
  productId: number
  productName: string
  mainImage: string | null
  totalQuantity: number
  totalAmount: number
}

/** 订单状态分布 */
export interface OrderStatusVO {
  status: number
  statusName: string
  count: number
}

/** 用户注册趋势 */
export interface UserRegistrationTrendVO {
  date: string
  count: number
}
```

- [ ] **Step 2: 创建工具函数**

创建 `frontend/src/utils/format.ts`：

```typescript
/** 格式化价格为人民币 */
export function formatPrice(price: number | string): string {
  const num = typeof price === 'string' ? parseFloat(price) : price
  return '¥' + num.toFixed(2)
}

/** 格式化日期时间 */
export function formatDateTime(dateStr: string | null | undefined): string {
  if (!dateStr) return '-'
  const d = new Date(dateStr)
  const pad = (n: number) => n.toString().padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

/** 格式化日期（不含时间） */
export function formatDate(dateStr: string | null | undefined): string {
  if (!dateStr) return '-'
  const d = new Date(dateStr)
  const pad = (n: number) => n.toString().padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

/** 订单状态文本 */
const ORDER_STATUS_MAP: Record<number, string> = {
  0: '待支付',
  1: '已支付',
  2: '待发货',
  3: '已发货',
  4: '已完成',
  5: '已取消',
  6: '退款中',
  7: '已退款',
}

/** 订单状态颜色 (Element Plus tag type) */
const ORDER_STATUS_COLOR: Record<number, string> = {
  0: 'warning',
  1: 'primary',
  2: 'info',
  3: 'primary',
  4: 'success',
  5: 'info',
  6: 'warning',
  7: 'success',
}

export function getOrderStatusText(status: number): string {
  return ORDER_STATUS_MAP[status] ?? '未知'
}

export function getOrderStatusColor(status: number): string {
  return ORDER_STATUS_COLOR[status] ?? 'info'
}

/** 通知类型文本 */
const NOTIFICATION_TYPE_MAP: Record<string, string> = {
  ORDER: '订单通知',
  SYSTEM: '系统通知',
  PROMOTION: '促销活动',
}

export function getNotificationTypeText(type: string): string {
  return NOTIFICATION_TYPE_MAP[type] ?? type
}
```

- [ ] **Step 3: 创建全局样式**

创建 `frontend/src/assets/styles/global.css`：

```css
* {
  margin: 0;
  padding: 0;
  box-sizing: border-box;
}

html, body, #app {
  height: 100%;
  font-family: 'Helvetica Neue', Helvetica, 'PingFang SC', 'Hiragino Sans GB',
    'Microsoft YaHei', '微软雅黑', Arial, sans-serif;
}

a {
  text-decoration: none;
  color: inherit;
}

.page-container {
  max-width: 1200px;
  margin: 0 auto;
  padding: 20px;
}
```

- [ ] **Step 4: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/
git commit -m "chore(frontend): add API type definitions, utility functions, and global styles"
```

---

### Task 4: Axios 请求层（JWT 自动刷新）

- [ ] **Step 1: 创建 Axios 实例 + 拦截器**

创建 `frontend/src/api/request.ts`：

```typescript
import axios from 'axios'
import type { Result } from '@/types/api'
import { ElMessage } from 'element-plus'

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  timeout: 10000,
})

// 请求拦截器：自动附加 access token
request.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('accessToken')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

// 响应拦截器：统一错误处理 + 401 token 刷新
let isRefreshing = false
let pendingRequests: Array<(token: string) => void> = []

request.interceptors.response.use(
  (response) => {
    const res = response.data as Result
    if (res.code !== 200) {
      ElMessage.error(res.message || '请求失败')
      // 401 且有 refresh token，尝试刷新
      if (res.code === 401 || response.status === 401) {
        return handleTokenRefresh(response.config)
      }
      return Promise.reject(new Error(res.message))
    }
    return response.data
  },
  (error) => {
    if (error.response?.status === 401) {
      return handleTokenRefresh(error.config)
    }
    ElMessage.error(error.response?.data?.message || error.message || '网络错误')
    return Promise.reject(error)
  }
)

function handleTokenRefresh(config: any) {
  const refreshToken = localStorage.getItem('refreshToken')
  if (!refreshToken) {
    clearAuthAndRedirect()
    return Promise.reject(new Error('登录已过期'))
  }

  if (isRefreshing) {
    return new Promise((resolve) => {
      pendingRequests.push((token: string) => {
        config.headers.Authorization = `Bearer ${token}`
        resolve(request(config))
      })
    })
  }

  isRefreshing = true
  return axios
    .post(`${import.meta.env.VITE_API_BASE_URL}/api/auth/refresh`, {
      refreshToken,
    })
    .then((res: any) => {
      const data = res.data?.data || res.data
      localStorage.setItem('accessToken', data.accessToken)
      localStorage.setItem('refreshToken', data.refreshToken)
      config.headers.Authorization = `Bearer ${data.accessToken}`
      pendingRequests.forEach((cb) => cb(data.accessToken))
      pendingRequests = []
      return request(config)
    })
    .catch(() => {
      clearAuthAndRedirect()
      return Promise.reject(new Error('登录已过期'))
    })
    .finally(() => {
      isRefreshing = false
    })
}

function clearAuthAndRedirect() {
  localStorage.removeItem('accessToken')
  localStorage.removeItem('refreshToken')
  localStorage.removeItem('userInfo')
  window.location.href = '/login'
}

export default request
```

- [ ] **Step 2: 创建认证 API**

创建 `frontend/src/api/auth.ts`：

```typescript
import request from './request'
import type { Result, LoginRequest, LoginResponse, RegisterRequest } from '@/types/api'

/** 用户登录 */
export function login(data: LoginRequest): Promise<Result<LoginResponse>> {
  return request.post('/api/auth/login', data)
}

/** 用户注册 */
export function register(data: RegisterRequest): Promise<Result<void>> {
  return request.post('/api/auth/register', data)
}
```

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/api/
git commit -m "feat(frontend): add Axios request layer with JWT auto-refresh and auth API"
```

---

### Task 5: Pinia 用户状态管理

- [ ] **Step 1: 创建 user store**

创建 `frontend/src/stores/user.ts`：

```typescript
import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import type { User, LoginRequest, RegisterRequest, UpdateUserRequest } from '@/types/api'
import { login as loginApi, register as registerApi } from '@/api/auth'
import request from '@/api/request'
import { ElMessage } from 'element-plus'

export const useUserStore = defineStore('user', () => {
  const token = ref<string>(localStorage.getItem('accessToken') || '')
  const refreshToken = ref<string>(localStorage.getItem('refreshToken') || '')
  const userInfo = ref<User | null>(null)

  const isLoggedIn = computed(() => !!token.value)
  const isAdmin = computed(() => userInfo.value?.role === 'ADMIN')
  const username = computed(() => userInfo.value?.username || userInfo.value?.nickname || '')
  const avatar = computed(() => userInfo.value?.avatar || '')

  /** 登录 */
  async function login(data: LoginRequest) {
    const res = await loginApi(data)
    const data_ = res.data
    token.value = data_.accessToken
    refreshToken.value = data_.refreshToken
    localStorage.setItem('accessToken', data_.accessToken)
    localStorage.setItem('refreshToken', data_.refreshToken)
    // 登录后获取用户信息
    await fetchUserInfo()
    return data_
  }

  /** 注册 */
  async function register(data: RegisterRequest) {
    await registerApi(data)
  }

  /** 获取用户信息 */
  async function fetchUserInfo() {
    const res: any = await request.get('/api/user/info')
    userInfo.value = res.data
    localStorage.setItem('userInfo', JSON.stringify(res.data))
  }

  /** 更新用户信息 */
  async function updateUserInfo(data: UpdateUserRequest) {
    await request.put('/api/user/info', data)
    await fetchUserInfo()
  }

  /** 退出登录 */
  function logout() {
    token.value = ''
    refreshToken.value = ''
    userInfo.value = null
    localStorage.removeItem('accessToken')
    localStorage.removeItem('refreshToken')
    localStorage.removeItem('userInfo')
  }

  /** 从 localStorage 恢复登录态 */
  function restoreSession() {
    const storedToken = localStorage.getItem('accessToken')
    const storedUser = localStorage.getItem('userInfo')
    if (storedToken) {
      token.value = storedToken
    }
    if (storedUser) {
      try {
        userInfo.value = JSON.parse(storedUser)
      } catch {
        // ignore
      }
    }
  }

  return {
    token,
    refreshToken,
    userInfo,
    isLoggedIn,
    isAdmin,
    username,
    avatar,
    login,
    register,
    fetchUserInfo,
    updateUserInfo,
    logout,
    restoreSession,
  }
})
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/stores/
git commit -m "feat(frontend): add Pinia user store with login, register, session restore"
```

---

### Task 6: Vue Router 配置 + 导航守卫

- [ ] **Step 1: 创建路由配置**

创建 `frontend/src/router/index.ts`：

```typescript
import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/auth/LoginView.vue'),
    meta: { title: '登录', public: true },
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/views/auth/RegisterView.vue'),
    meta: { title: '注册', public: true },
  },
  {
    path: '/',
    component: () => import('@/layouts/DefaultLayout.vue'),
    children: [
      {
        path: '',
        name: 'Home',
        component: () => import('@/views/home/HomeView.vue'),
        meta: { title: '首页', public: true },
      },
      {
        path: 'products',
        name: 'Products',
        component: () => import('@/views/product/ProductListView.vue'),
        meta: { title: '商品列表', public: true },
      },
      {
        path: 'products/:id',
        name: 'ProductDetail',
        component: () => import('@/views/product/ProductDetailView.vue'),
        meta: { title: '商品详情', public: true },
      },
      {
        path: 'search',
        name: 'Search',
        component: () => import('@/views/search/SearchView.vue'),
        meta: { title: '搜索', public: true },
      },
      {
        path: 'cart',
        name: 'Cart',
        component: () => import('@/views/cart/CartView.vue'),
        meta: { title: '购物车', requiresAuth: true },
      },
      {
        path: 'order/checkout',
        name: 'OrderCheckout',
        component: () => import('@/views/order/CheckoutView.vue'),
        meta: { title: '确认订单', requiresAuth: true },
      },
      {
        path: 'orders',
        name: 'Orders',
        component: () => import('@/views/order/OrderListView.vue'),
        meta: { title: '我的订单', requiresAuth: true },
      },
      {
        path: 'orders/:id',
        name: 'OrderDetail',
        component: () => import('@/views/order/OrderDetailView.vue'),
        meta: { title: '订单详情', requiresAuth: true },
      },
      {
        path: 'user/profile',
        name: 'UserProfile',
        component: () => import('@/views/user/ProfileView.vue'),
        meta: { title: '个人中心', requiresAuth: true },
      },
      {
        path: 'user/addresses',
        name: 'UserAddresses',
        component: () => import('@/views/user/AddressView.vue'),
        meta: { title: '地址管理', requiresAuth: true },
      },
      {
        path: 'seckill',
        name: 'Seckill',
        component: () => import('@/views/seckill/SeckillView.vue'),
        meta: { title: '秒杀专区', public: true },
      },
      {
        path: 'notifications',
        name: 'Notifications',
        component: () => import('@/views/notification/NotificationView.vue'),
        meta: { title: '消息通知', requiresAuth: true },
      },
    ],
  },
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    children: [
      {
        path: '',
        name: 'AdminDashboard',
        component: () => import('@/views/admin/DashboardView.vue'),
        meta: { title: '管理后台', requiresAuth: true, requiresAdmin: true },
      },
      {
        path: 'products',
        name: 'AdminProducts',
        component: () => import('@/views/admin/ProductListView.vue'),
        meta: { title: '商品管理', requiresAuth: true, requiresAdmin: true },
      },
      {
        path: 'products/create',
        name: 'AdminProductCreate',
        component: () => import('@/views/admin/ProductFormView.vue'),
        meta: { title: '创建商品', requiresAuth: true, requiresAdmin: true },
      },
      {
        path: 'products/edit/:id',
        name: 'AdminProductEdit',
        component: () => import('@/views/admin/ProductFormView.vue'),
        meta: { title: '编辑商品', requiresAuth: true, requiresAdmin: true },
      },
      {
        path: 'orders',
        name: 'AdminOrders',
        component: () => import('@/views/admin/OrderManageView.vue'),
        meta: { title: '订单管理', requiresAuth: true, requiresAdmin: true },
      },
      {
        path: 'users',
        name: 'AdminUsers',
        component: () => import('@/views/admin/UserManageView.vue'),
        meta: { title: '用户管理', requiresAuth: true, requiresAdmin: true },
      },
      {
        path: 'seckill',
        name: 'AdminSeckill',
        component: () => import('@/views/admin/SeckillManageView.vue'),
        meta: { title: '秒杀管理', requiresAuth: true, requiresAdmin: true },
      },
      {
        path: 'categories',
        name: 'AdminCategories',
        component: () => import('@/views/admin/CategoryManageView.vue'),
        meta: { title: '分类管理', requiresAuth: true, requiresAdmin: true },
      },
    ],
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/',
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

export default router
```

- [ ] **Step 2: 创建导航守卫**

创建 `frontend/src/router/guards.ts`：

```typescript
import type { Router } from 'vue-router'
import { useUserStore } from '@/stores/user'

export function setupRouterGuards(router: Router) {
  router.beforeEach((to, _from, next) => {
    // 更新页面标题
    document.title = `${to.meta.title || 'B2C商城'} - B2C电商平台`

    const userStore = useUserStore()
    userStore.restoreSession()

    // 公开页面直接放行
    if (to.meta.public) {
      next()
      return
    }

    // 需要登录但未登录 → 跳转登录
    if (to.meta.requiresAuth && !userStore.isLoggedIn) {
      next({ path: '/login', query: { redirect: to.fullPath } })
      return
    }

    // 需要管理员权限
    if (to.meta.requiresAdmin && !userStore.isAdmin) {
      next('/')
      return
    }

    next()
  })
}
```

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/router/
git commit -m "feat(frontend): add Vue Router with all routes and navigation guards"
```

---

### Task 7: DefaultLayout（用户端布局）

- [ ] **Step 1: 创建用户端布局**

创建 `frontend/src/layouts/DefaultLayout.vue`：

```vue
<script setup lang="ts">
import { ref, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { Search } from '@element-plus/icons-vue'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const searchKeyword = ref('')

const isLoggedIn = computed(() => userStore.isLoggedIn)
const isAdmin = computed(() => userStore.isAdmin)
const displayName = computed(() => userStore.username)
const unreadCount = ref(0) // Phase 4 中实现 WebSocket 后更新

function handleSearch() {
  if (searchKeyword.value.trim()) {
    router.push({ path: '/search', query: { keyword: searchKeyword.value.trim() } })
  }
}

function goLogin() {
  router.push('/login')
}

function goProfile() {
  router.push('/user/profile')
}

function goCart() {
  router.push('/cart')
}

function goOrders() {
  router.push('/orders')
}

function goAdmin() {
  router.push('/admin')
}

function goNotifications() {
  router.push('/notifications')
}

function handleLogout() {
  userStore.logout()
  router.push('/')
}

function goSeckill() {
  router.push('/seckill')
}
</script>

<template>
  <div class="default-layout">
    <!-- 顶部导航 -->
    <el-header class="header">
      <div class="header-content">
        <div class="logo" @click="router.push('/')">
          B2C 商城
        </div>

        <div class="search-bar">
          <el-input
            v-model="searchKeyword"
            placeholder="搜索商品..."
            :prefix-icon="Search"
            clearable
            @keyup.enter="handleSearch"
            size="large"
          />
        </div>

        <div class="header-actions">
          <template v-if="isLoggedIn">
            <el-badge :value="unreadCount" :hidden="unreadCount === 0" class="badge-item">
              <el-button text @click="goNotifications">消息</el-button>
            </el-badge>
            <el-button text @click="goCart">购物车</el-button>
            <el-button text @click="goOrders">我的订单</el-button>
            <el-button text @click="goSeckill">秒杀</el-button>
            <el-dropdown @command="handleLogout">
              <span class="user-name">{{ displayName }} ▾</span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item @click="goProfile">个人中心</el-dropdown-item>
                  <el-dropdown-item v-if="isAdmin" @click="goAdmin">管理后台</el-dropdown-item>
                  <el-dropdown-item divided @click="handleLogout">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <el-button type="primary" @click="goLogin">登录 / 注册</el-button>
          </template>
        </div>
      </div>
    </el-header>

    <!-- 主内容区 -->
    <el-main class="main-content">
      <router-view />
    </el-main>

    <!-- 底部 -->
    <el-footer class="footer">
      <p>B2C 电商平台 &copy; 2026 — 基于 Vue 3 + Spring Boot 3</p>
    </el-footer>
  </div>
</template>

<style scoped>
.default-layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.header {
  background: #fff;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
  position: sticky;
  top: 0;
  z-index: 100;
  height: 60px;
}

.header-content {
  max-width: 1200px;
  margin: 0 auto;
  display: flex;
  align-items: center;
  height: 100%;
  gap: 24px;
  padding: 0 20px;
}

.logo {
  font-size: 20px;
  font-weight: 700;
  color: #409eff;
  cursor: pointer;
  white-space: nowrap;
}

.search-bar {
  flex: 1;
  max-width: 480px;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  white-space: nowrap;
}

.badge-item {
  margin-right: 8px;
}

.user-name {
  cursor: pointer;
  font-size: 14px;
}

.main-content {
  flex: 1;
  padding: 20px;
  max-width: 1200px;
  width: 100%;
  margin: 0 auto;
  box-sizing: border-box;
}

.footer {
  background: #f5f5f5;
  text-align: center;
  color: #999;
  font-size: 13px;
  height: 60px;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
```

- [ ] **Step 2: 创建管理端布局**

创建 `frontend/src/layouts/AdminLayout.vue`：

```vue
<script setup lang="ts">
import { ref, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'
import {
  Management,
  Goods,
  Order,
  User,
  Timer,
  Grid,
} from '@element-plus/icons-vue'

const router = useRouter()
const userStore = useUserStore()

const isCollapse = ref(false)

const menuItems = [
  { index: '/admin', title: '仪表盘', icon: Management },
  { index: '/admin/products', title: '商品管理', icon: Goods },
  { index: '/admin/orders', title: '订单管理', icon: Order },
  { index: '/admin/users', title: '用户管理', icon: User },
  { index: '/admin/seckill', title: '秒杀管理', icon: Timer },
  { index: '/admin/categories', title: '分类管理', icon: Grid },
]

const activeMenu = computed(() => {
  const path = route.path
  // 对子路由匹配父菜单
  if (path.startsWith('/admin/products/create') || path.startsWith('/admin/products/edit')) {
    return '/admin/products'
  }
  return path
})

function handleMenuSelect(index: string) {
  router.push(index)
}

function goHome() {
  router.push('/')
}

function handleLogout() {
  userStore.logout()
  router.push('/login')
}
</script>

<template>
  <el-container class="admin-layout">
    <el-aside :width="isCollapse ? '64px' : '200px'" class="aside">
      <div class="logo" @click="goHome">
        B2C 管理后台
      </div>
      <el-menu
        :default-active="activeMenu"
        :collapse="isCollapse"
        @select="handleMenuSelect"
        background-color="#304156"
        text-color="#bfcbd9"
        active-text-color="#409eff"
        router
      >
        <el-menu-item v-for="item in menuItems" :key="item.index" :index="item.index">
          <el-icon><component :is="item.icon" /></el-icon>
          <template #title>{{ item.title }}</template>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="admin-header">
        <el-icon
          class="collapse-btn"
          @click="isCollapse = !isCollapse"
        >
          <Fold v-if="!isCollapse" />
          <Expand v-else />
        </el-icon>
        <div class="header-right">
          <el-button text @click="goHome">回到前台</el-button>
          <el-button text @click="handleLogout">退出登录</el-button>
        </div>
      </el-header>

      <el-main class="admin-main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.admin-layout {
  min-height: 100vh;
}

.aside {
  background: #304156;
  transition: width 0.3s;
  overflow: hidden;
}

.logo {
  height: 60px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 16px;
  font-weight: 700;
  cursor: pointer;
  white-space: nowrap;
  overflow: hidden;
}

.admin-header {
  background: #fff;
  box-shadow: 0 1px 4px rgba(0, 0, 0, 0.08);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
  height: 60px;
}

.collapse-btn {
  font-size: 20px;
  cursor: pointer;
}

.header-right {
  display: flex;
  gap: 8px;
}

.admin-main {
  background: #f0f2f5;
  min-height: calc(100vh - 60px);
}
</style>
```

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/layouts/
git commit -m "feat(frontend): add DefaultLayout and AdminLayout with navigation and responsive menu"
```

---

### Task 8: 登录注册页面

- [ ] **Step 1: 创建登录页**

创建 `frontend/src/views/auth/LoginView.vue`：

```vue
<script setup lang="ts">
import { ref, reactive } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const formRef = ref<FormInstance>()
const loading = ref(false)

const form = reactive({
  username: '',
  password: '',
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

async function handleLogin() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await userStore.login(form)
    ElMessage.success('登录成功')
    const redirect = (route.query.redirect as string) || '/'
    router.push(redirect)
  } catch (e: any) {
    // 错误已由 Axios 拦截器处理
  } finally {
    loading.value = false
  }
}

function goRegister() {
  router.push('/register')
}
</script>

<template>
  <div class="login-page">
    <div class="login-card">
      <h2>登录</h2>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="0" size="large">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="用户名" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" placeholder="密码" show-password />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" style="width: 100%" @click="handleLogin">
            登 录
          </el-button>
        </el-form-item>
      </el-form>
      <p class="switch-text">
        还没有账号？<el-link type="primary" @click="goRegister">立即注册</el-link>
      </p>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
}

.login-card {
  width: 400px;
  padding: 40px;
  background: #fff;
  border-radius: 8px;
  box-shadow: 0 4px 24px rgba(0, 0, 0, 0.15);
}

.login-card h2 {
  text-align: center;
  margin-bottom: 24px;
  color: #333;
}

.switch-text {
  text-align: center;
  margin-top: 16px;
  color: #999;
  font-size: 14px;
}
</style>
```

- [ ] **Step 2: 创建注册页**

创建 `frontend/src/views/auth/RegisterView.vue`：

```vue
<script setup lang="ts">
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'

const router = useRouter()
const userStore = useUserStore()

const formRef = ref<FormInstance>()
const loading = ref(false)

const form = reactive({
  username: '',
  password: '',
  confirmPassword: '',
  email: '',
})

const rules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 50, message: '用户名长度 3-50 个字符', trigger: 'blur' },
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 50, message: '密码长度 6-50 个字符', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请确认密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== form.password) {
          callback(new Error('两次输入的密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur',
    },
  ],
  email: [
    { type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' },
  ],
}

async function handleRegister() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await userStore.register({
      username: form.username,
      password: form.password,
      email: form.email || undefined,
    })
    ElMessage.success('注册成功，请登录')
    router.push('/login')
  } catch (e: any) {
    // 错误已由 Axios 拦截器处理
  } finally {
    loading.value = false
  }
}

function goLogin() {
  router.push('/login')
}
</script>

<template>
  <div class="register-page">
    <div class="register-card">
      <h2>注册</h2>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="0" size="large">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="用户名" />
        </el-form-item>
        <el-form-item prop="email">
          <el-input v-model="form.email" placeholder="邮箱（选填）" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" placeholder="密码" show-password />
        </el-form-item>
        <el-form-item prop="confirmPassword">
          <el-input v-model="form.confirmPassword" type="password" placeholder="确认密码" show-password />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="loading" style="width: 100%" @click="handleRegister">
            注 册
          </el-button>
        </el-form-item>
      </el-form>
      <p class="switch-text">
        已有账号？<el-link type="primary" @click="goLogin">立即登录</el-link>
      </p>
    </div>
  </div>
</template>

<style scoped>
.register-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
}

.register-card {
  width: 400px;
  padding: 40px;
  background: #fff;
  border-radius: 8px;
  box-shadow: 0 4px 24px rgba(0, 0, 0, 0.15);
}

.register-card h2 {
  text-align: center;
  margin-bottom: 24px;
  color: #333;
}

.switch-text {
  text-align: center;
  margin-top: 16px;
  color: #999;
  font-size: 14px;
}
</style>
```

- [ ] **Step 3: 创建首页占位页**

创建 `frontend/src/views/home/HomeView.vue`：

```vue
<template>
  <div class="home-page">
    <el-empty description="首页 — Phase 2 中实现商品展示" />
  </div>
</template>
```

- [ ] **Step 4: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/
git commit -m "feat(frontend): add login, register, and home placeholder pages"
```

---

### Task 9: 入口文件组装 + 验证运行

- [ ] **Step 1: 配置 main.ts**

替换 `frontend/src/main.ts`：

```typescript
import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import zhCn from 'element-plus/dist/locale/zh-cn.mjs'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'

import App from './App.vue'
import router from './router'
import { setupRouterGuards } from './router/guards'
import './assets/styles/global.css'

const app = createApp(App)

// 注册所有 Element Plus 图标
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })

setupRouterGuards(router)

app.mount('#app')
```

- [ ] **Step 2: 配置 App.vue**

替换 `frontend/src/App.vue`：

```vue
<template>
  <router-view />
</template>
```

- [ ] **Step 3: 创建所有占位页面（避免路由报错）**

需要为后续 Phase 的路由创建占位页面，否则 Vite 编译会报错。创建以下占位文件（每个文件内容相同）：

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend/src/views

# 创建目录结构
mkdir -p product cart order user seckill notification admin

# 创建占位页面
for dir in product cart order user seckill notification admin; do
  for file in ${dir}/*.vue; do
    echo '<template><div class="page-container"><el-empty description="页面开发中..." /></div></template>' > "$file"
  done
done
```

实际上，手动创建以下占位文件。每个文件内容为：

**frontend/src/views/product/ProductListView.vue:**
```vue
<template><div class="page-container"><el-empty description="商品列表 — Phase 2 实现" /></div></template>
```

**frontend/src/views/product/ProductDetailView.vue:**
```vue
<template><div class="page-container"><el-empty description="商品详情 — Phase 2 实现" /></div></template>
```

**frontend/src/views/search/SearchView.vue:**
```vue
<template><div class="page-container"><el-empty description="搜索 — Phase 2 实现" /></div></template>
```

**frontend/src/views/cart/CartView.vue:**
```vue
<template><div class="page-container"><el-empty description="购物车 — Phase 3 实现" /></div></template>
```

**frontend/src/views/order/CheckoutView.vue:**
```vue
<template><div class="page-container"><el-empty description="确认订单 — Phase 3 实现" /></div></template>
```

**frontend/src/views/order/OrderListView.vue:**
```vue
<template><div class="page-container"><el-empty description="订单列表 — Phase 3 实现" /></div></template>
```

**frontend/src/views/order/OrderDetailView.vue:**
```vue
<template><div class="page-container"><el-empty description="订单详情 — Phase 3 实现" /></div></template>
```

**frontend/src/views/user/ProfileView.vue:**
```vue
<template><div class="page-container"><el-empty description="个人中心 — Phase 4 实现" /></div></template>
```

**frontend/src/views/user/AddressView.vue:**
```vue
<template><div class="page-container"><el-empty description="地址管理 — Phase 4 实现" /></div></template>
```

**frontend/src/views/seckill/SeckillView.vue:**
```vue
<template><div class="page-container"><el-empty description="秒杀专区 — Phase 5 实现" /></div></template>
```

**frontend/src/views/notification/NotificationView.vue:**
```vue
<template><div class="page-container"><el-empty description="消息通知 — Phase 4 实现" /></div></template>
```

**frontend/src/views/admin/DashboardView.vue:**
```vue
<template><div class="page-container"><el-empty description="管理仪表盘 — Phase 6 实现" /></div></template>
```

**frontend/src/views/admin/ProductListView.vue:**
```vue
<template><div class="page-container"><el-empty description="商品管理 — Phase 6 实现" /></div></template>
```

**frontend/src/views/admin/ProductFormView.vue:**
```vue
<template><div class="page-container"><el-empty description="商品表单 — Phase 6 实现" /></div></template>
```

**frontend/src/views/admin/OrderManageView.vue:**
```vue
<template><div class="page-container"><el-empty description="订单管理 — Phase 7 实现" /></div></template>
```

**frontend/src/views/admin/UserManageView.vue:**
```vue
<template><div class="page-container"><el-empty description="用户管理 — Phase 7 实现" /></div></template>
```

**frontend/src/views/admin/SeckillManageView.vue:**
```vue
<template><div class="page-container"><el-empty description="秒杀管理 — Phase 7 实现" /></div></template>
```

**frontend/src/views/admin/CategoryManageView.vue:**
```vue
<template><div class="page-container"><el-empty description="分类管理 — Phase 6 实现" /></div></template>
```

- [ ] **Step 4: 验证编译和运行**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend
npx vue-tsc --noEmit
```

Expected: 无错误。

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend
npm run dev
```

Expected: `VITE v5.x.x ready in Xms`，浏览器打开 `http://localhost:5173` 显示登录页。

验证以下功能：
1. 打开 `http://localhost:5173/login` → 显示登录表单
2. 打开 `http://localhost:5173/register` → 显示注册表单
3. 注册一个新用户 → 成功跳转登录页
4. 登录 → 成功跳转首页
5. 点击"购物车" → 正常显示（占位页）
6. 点击用户名下拉 → "管理后台"（如果注册的是管理员）
7. 打开 `http://localhost:5173/admin` → 显示管理端布局

在终端按 `Ctrl+C` 停止开发服务器。

- [ ] **Step 5: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/
git commit -m "feat(frontend): complete Phase 1 - project setup, auth, layouts, router with guards"
```

---

## Phase 1 完成标志

- [ ] Vite 项目创建成功，可 `npm run dev` 启动
- [ ] Element Plus + Pinia + Vue Router + Axios 安装配置完成
- [ ] Axios 请求层封装完成，支持 JWT 自动刷新
- [ ] Pinia user store 实现登录/注册/退出/状态恢复
- [ ] Vue Router 配置完成，所有路由已注册（含占位页面）
- [ ] 导航守卫实现：公开页面放行，需登录页面拦截，管理员页面鉴权
- [ ] DefaultLayout 实现：顶部导航 + 搜索栏 + 登录态菜单 + 底部
- [ ] AdminLayout 实现：侧边栏菜单 + 顶栏 + 折叠
- [ ] 登录页功能完整：表单校验 + 登录 API 调用 + Token 存储
- [ ] 注册页功能完整：表单校验 + 确认密码 + 注册 API 调用
- [ ] 所有路由可访问（不报 404），后续 Phase 页面为占位页
- [ ] TypeScript 编译无错误

## Phase 1 总结

Phase 1 搭建了前端项目的完整基础设施。产出包括：
- **Axios 请求层** — JWT 双 token 自动刷新，401 无感重试，统一错误提示
- **Pinia 用户状态** — 登录态管理、角色判断、localStorage 持久化
- **双布局架构** — 用户端 DefaultLayout（Header/Footer）+ 管理端 AdminLayout（侧边栏）
- **路由守卫** — 公开/认证/管理员三级权限控制
- **完整类型定义** — 66 个 API 接口对应的 TypeScript 类型
- **登录注册** — 表单校验 + API 对接 + 跳转逻辑
