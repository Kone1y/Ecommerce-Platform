# Frontend Phase 7: Admin Order Management + User Management + Seckill Management

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现管理端三个核心管理页面 — 订单管理（查询/详情/发货/退款）、用户管理（查询/详情/启禁用）、秒杀管理（CRUD + 状态切换），以及对应的 API 请求层。

**Architecture:** 基于 Phase 6 已搭建的管理端 AdminLayout + Element Plus 组件体系，新建三个管理页面视图。API 层遵循 `frontend/src/api/request.ts` 的 Axios 封装，所有请求自动附加 JWT token。页面均使用 El-Table + El-Dialog + El-Form 的 CRUD 标准模式。

**Tech Stack:** Vue 3.4 + TypeScript 5 + Element Plus 2.7 + Axios 1.7

**Project Root:** `D:\AppCode\langchain\ecommerce-platform`
**Frontend Root:** `D:/AppCode/langchain/ecommerce-platform/frontend`
**Base URL (dev):** `http://localhost:8080`

**Prerequisites:** Phase 1-6 已完成。后端服务运行在 8080 端口。`frontend/src/api/request.ts` 已存在，封装了 JWT 自动刷新和统一错误处理。

---

## 文件结构总览

```
ecommerce-platform/
  frontend/src/
    api/
      admin/
        order.ts                   (new) — 订单管理 API
        user.ts                    (new) — 用户管理 API
        seckill.ts                 (new) — 秒杀管理 API
    views/admin/
      OrderManageView.vue          (replace placeholder) — 订单管理页
      UserManageView.vue           (replace placeholder) — 用户管理页
      SeckillManageView.vue        (replace placeholder) — 秒杀管理页
      SeckillFormDialog.vue        (new) — 秒杀创建/编辑弹窗组件
    types/
      api.ts                       (existing, no changes needed)
    utils/
      format.ts                    (existing, no changes needed)
```

---

## 后端 API 详情（已验证源码）

### 订单管理（AdminOrderController）

| 方法 | 路径 | 参数 | 响应 |
|------|------|------|------|
| GET | `/api/admin/orders` | `pageNum, pageSize, orderNo?, userId?, status?` | `Result<PageResult<Order>>` |
| GET | `/api/admin/orders/{id}` | path: id | `Result<Order>` |
| GET | `/api/admin/orders/{id}/items` | path: id | `Result<List<OrderItem>>` |
| PUT | `/api/admin/orders/{id}/ship` | path: id | `Result<Void>` |
| PUT | `/api/admin/orders/{id}/refund` | path: id | `Result<Void>` |

**Order entity fields:** id, orderNo, userId, totalAmount, status (0-7), payMethod, payTime, shippingTime, finishTime, addressSnapshot, remark, createTime, updateTime

**OrderItem entity fields:** id, orderId, productId, skuId, productName, productImage, skuName, quantity, unitPrice, createTime

### 用户管理（AdminUserController）

| 方法 | 路径 | 参数 | 响应 |
|------|------|------|------|
| GET | `/api/admin/users` | `pageNum, pageSize, username?, phone?, status?, role?` | `Result<PageResult<User>>` |
| GET | `/api/admin/users/{id}` | path: id | `Result<User>` |
| PUT | `/api/admin/users/{id}/status` | path: id, body: `{status: 0/1}` | `Result<Void>` |

**User entity fields:** id, username, email, phone, nickname, avatar, status, role, createTime, updateTime

### 秒杀管理（SeckillAdminController）

| 方法 | 路径 | 参数 | 响应 |
|------|------|------|------|
| GET | `/api/admin/seckill` | 无 | `Result<List<SeckillProduct>>` |
| GET | `/api/admin/seckill/{id}` | path: id | `Result<SeckillProduct>` |
| POST | `/api/admin/seckill` | body: `SeckillProductRequest` | `Result<Long>` |
| PUT | `/api/admin/seckill/{id}` | path: id, body: `SeckillProductRequest` | `Result<Void>` |
| PUT | `/api/admin/seckill/{id}/status` | path: id, body: `{status: 0/1/2}` | `Result<Void>` |
| DELETE | `/api/admin/seckill/{id}` | path: id | `Result<Void>` |

**SeckillProduct entity fields:** id, productId, skuId, seckillPrice, totalStock, availableStock, startTime, endTime, status, createTime

**SeckillProductRequest fields:** productId, skuId, seckillPrice, totalStock, startTime, endTime (all @NotNull)

**秒杀状态映射:** 0=未开始, 1=进行中, 2=已结束

---

## Task 1: API 层 — admin/order.ts, admin/user.ts, admin/seckill.ts

- [ ] **Step 1: 创建 `frontend/src/api/admin/order.ts`**

```typescript
import request from '../request'
import type { Result, PageResult, Order, OrderItemVO } from '@/types/api'

/** 管理端订单查询参数 */
export interface AdminOrderQuery {
  pageNum?: number
  pageSize?: number
  orderNo?: string
  userId?: number | string
  status?: number | string
}

/** 分页查询订单列表 */
export function getAdminOrders(params: AdminOrderQuery): Promise<Result<PageResult<Order>>> {
  return request.get('/api/admin/orders', { params })
}

/** 获取订单详情 */
export function getAdminOrderDetail(id: number): Promise<Result<Order>> {
  return request.get(`/api/admin/orders/${id}`)
}

/** 获取订单商品明细 */
export function getAdminOrderItems(id: number): Promise<Result<OrderItemVO[]>> {
  return request.get(`/api/admin/orders/${id}/items`)
}

/** 订单发货 */
export function shipOrder(id: number): Promise<Result<void>> {
  return request.put(`/api/admin/orders/${id}/ship`)
}

/** 订单退款 */
export function refundOrder(id: number): Promise<Result<void>> {
  return request.put(`/api/admin/orders/${id}/refund`)
}
```

- [ ] **Step 2: 创建 `frontend/src/api/admin/user.ts`**

```typescript
import request from '../request'
import type { Result, PageResult, User } from '@/types/api'

/** 管理端用户查询参数 */
export interface AdminUserQuery {
  pageNum?: number
  pageSize?: number
  username?: string
  phone?: string
  status?: number | string
  role?: string
}

/** 分页查询用户列表 */
export function getAdminUsers(params: AdminUserQuery): Promise<Result<PageResult<User>>> {
  return request.get('/api/admin/users', { params })
}

/** 获取用户详情 */
export function getAdminUserDetail(id: number): Promise<Result<User>> {
  return request.get(`/api/admin/users/${id}`)
}

/** 更新用户状态（启用/禁用） */
export function updateUserStatus(id: number, status: number): Promise<Result<void>> {
  return request.put(`/api/admin/users/${id}/status`, { status })
}
```

- [ ] **Step 3: 创建 `frontend/src/api/admin/seckill.ts`**

```typescript
import request from '../request'
import type { Result, SeckillProduct } from '@/types/api'

/** 秒杀创建/编辑请求体 */
export interface SeckillRequest {
  productId: number
  skuId: number
  seckillPrice: number
  totalStock: number
  startTime: string
  endTime: string
}

/** 获取秒杀商品列表（非分页） */
export function getAdminSeckillList(): Promise<Result<SeckillProduct[]>> {
  return request.get('/api/admin/seckill')
}

/** 获取秒杀商品详情 */
export function getAdminSeckillDetail(id: number): Promise<Result<SeckillProduct>> {
  return request.get(`/api/admin/seckill/${id}`)
}

/** 创建秒杀活动 */
export function createSeckill(data: SeckillRequest): Promise<Result<number>> {
  return request.post('/api/admin/seckill', data)
}

/** 更新秒杀活动 */
export function updateSeckill(id: number, data: Partial<SeckillRequest>): Promise<Result<void>> {
  return request.put(`/api/admin/seckill/${id}`, data)
}

/** 更新秒杀状态 */
export function updateSeckillStatus(id: number, status: number): Promise<Result<void>> {
  return request.put(`/api/admin/seckill/${id}/status`, { status })
}

/** 删除秒杀活动 */
export function deleteSeckill(id: number): Promise<Result<void>> {
  return request.delete(`/api/admin/seckill/${id}`)
}
```

- [ ] **Step 4: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/api/admin/
git commit -m "feat(frontend): add admin API layer for order, user, and seckill management"
```

---

## Task 2: OrderManageView（订单管理）

- [ ] **Step 1: 替换 `frontend/src/views/admin/OrderManageView.vue`**

```vue
<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance } from 'element-plus'
import { getAdminOrders, getAdminOrderDetail, getAdminOrderItems, shipOrder, refundOrder } from '@/api/admin/order'
import type { Order, OrderItemVO } from '@/types/api'
import { formatPrice, formatDateTime, getOrderStatusText, getOrderStatusColor } from '@/utils/format'

// 搜索表单
const searchFormRef = ref<FormInstance>()
const searchForm = reactive({
  orderNo: '',
  userId: '',
  status: undefined as number | undefined,
})

const statusOptions = [
  { label: '待支付', value: 0 },
  { label: '已支付', value: 1 },
  { label: '待发货', value: 2 },
  { label: '已发货', value: 3 },
  { label: '已完成', value: 4 },
  { label: '已取消', value: 5 },
  { label: '退款中', value: 6 },
  { label: '已退款', value: 7 },
]

// 表格数据
const tableData = ref<Order[]>([])
const loading = ref(false)
const pagination = reactive({
  current: 1,
  size: 10,
  total: 0,
})

// 订单详情弹窗
const detailVisible = ref(false)
const detailData = ref<Order | null>(null)
const detailItems = ref<OrderItemVO[]>([])
const detailLoading = ref(false)

// 加载订单列表
async function fetchOrders() {
  loading.value = true
  try {
    const res: any = await getAdminOrders({
      pageNum: pagination.current,
      pageSize: pagination.size,
      orderNo: searchForm.orderNo || undefined,
      userId: searchForm.userId ? Number(searchForm.userId) : undefined,
      status: searchForm.status ?? undefined,
    })
    const page = res.data
    tableData.value = page.records
    pagination.total = page.total
    pagination.current = page.current
  } finally {
    loading.value = false
  }
}

// 搜索
function handleSearch() {
  pagination.current = 1
  fetchOrders()
}

// 重置搜索
function handleReset() {
  searchForm.orderNo = ''
  searchForm.userId = ''
  searchForm.status = undefined
  handleSearch()
}

// 分页变化
function handlePageChange(page: number) {
  pagination.current = page
  fetchOrders()
}

function handleSizeChange(size: number) {
  pagination.size = size
  pagination.current = 1
  fetchOrders()
}

// 查看订单详情
async function handleViewDetail(row: Order) {
  detailVisible.value = true
  detailLoading.value = true
  detailItems.value = []
  try {
    const [detailRes, itemsRes]: any[] = await Promise.all([
      getAdminOrderDetail(row.id),
      getAdminOrderItems(row.id),
    ])
    detailData.value = detailRes.data
    detailItems.value = itemsRes.data
  } finally {
    detailLoading.value = false
  }
}

// 发货
async function handleShip(row: Order) {
  await ElMessageBox.confirm('确认该订单已发货？', '发货确认', {
    confirmButtonText: '确认发货',
    cancelButtonText: '取消',
    type: 'warning',
  })
  try {
    await shipOrder(row.id)
    ElMessage.success('发货成功')
    fetchOrders()
  } catch {
    // error handled by interceptor
  }
}

// 退款
async function handleRefund(row: Order) {
  await ElMessageBox.confirm('确认对该订单进行退款？退款操作不可撤销。', '退款确认', {
    confirmButtonText: '确认退款',
    cancelButtonText: '取消',
    type: 'warning',
  })
  try {
    await refundOrder(row.id)
    ElMessage.success('退款成功')
    fetchOrders()
  } catch {
    // error handled by interceptor
  }
}

onMounted(() => {
  fetchOrders()
})
</script>

<template>
  <div class="order-manage">
    <el-card shadow="never" class="search-card">
      <el-form ref="searchFormRef" :model="searchForm" inline>
        <el-form-item label="订单编号">
          <el-input
            v-model="searchForm.orderNo"
            placeholder="请输入订单编号"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="用户ID">
          <el-input
            v-model="searchForm.userId"
            placeholder="请输入用户ID"
            clearable
            style="width: 140px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="订单状态">
          <el-select
            v-model="searchForm.status"
            placeholder="全部"
            clearable
            style="width: 140px"
          >
            <el-option
              v-for="item in statusOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" style="margin-top: 16px">
      <el-table :data="tableData" v-loading="loading" stripe border style="width: 100%">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="orderNo" label="订单编号" width="220" show-overflow-tooltip />
        <el-table-column prop="userId" label="用户ID" width="100" />
        <el-table-column label="订单金额" width="120" align="right">
          <template #default="{ row }">
            <span style="color: #e6a23c; font-weight: 600">{{ formatPrice(row.totalAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="getOrderStatusColor(row.status) as any" size="small">
              {{ getOrderStatusText(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="支付时间" width="180">
          <template #default="{ row }">
            {{ formatDateTime(row.payTime) }}
          </template>
        </el-table-column>
        <el-table-column label="下单时间" width="180">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleViewDetail(row)">
              详情
            </el-button>
            <el-button
              v-if="row.status === 2"
              type="success"
              link
              size="small"
              @click="handleShip(row)"
            >
              发货
            </el-button>
            <el-button
              v-if="row.status === 1 || row.status === 2"
              type="warning"
              link
              size="small"
              @click="handleRefund(row)"
            >
              退款
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div style="margin-top: 16px; display: flex; justify-content: flex-end">
        <el-pagination
          v-model:current-page="pagination.current"
          v-model:page-size="pagination.size"
          :total="pagination.total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 订单详情弹窗 -->
    <el-dialog v-model="detailVisible" title="订单详情" width="700px" destroy-on-close>
      <div v-loading="detailLoading">
        <template v-if="detailData">
          <el-descriptions :column="2" border style="margin-bottom: 20px">
            <el-descriptions-item label="订单编号">{{ detailData.orderNo }}</el-descriptions-item>
            <el-descriptions-item label="用户ID">{{ detailData.userId }}</el-descriptions-item>
            <el-descriptions-item label="订单金额">
              <span style="color: #e6a23c; font-weight: 600">{{ formatPrice(detailData.totalAmount) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="getOrderStatusColor(detailData.status) as any" size="small">
                {{ getOrderStatusText(detailData.status) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="支付方式">{{ detailData.payMethod || '-' }}</el-descriptions-item>
            <el-descriptions-item label="支付时间">{{ formatDateTime(detailData.payTime) }}</el-descriptions-item>
            <el-descriptions-item label="发货时间">{{ formatDateTime(detailData.shippingTime) }}</el-descriptions-item>
            <el-descriptions-item label="完成时间">{{ formatDateTime(detailData.finishTime) }}</el-descriptions-item>
            <el-descriptions-item label="下单时间">{{ formatDateTime(detailData.createTime) }}</el-descriptions-item>
            <el-descriptions-item label="备注">{{ detailData.remark || '-' }}</el-descriptions-item>
          </el-descriptions>

          <h4 style="margin: 16px 0 12px">商品明细</h4>
          <el-table :data="detailItems" border size="small">
            <el-table-column prop="productName" label="商品名称" show-overflow-tooltip />
            <el-table-column prop="skuName" label="规格" width="120" />
            <el-table-column prop="quantity" label="数量" width="80" align="center" />
            <el-table-column label="单价" width="120" align="right">
              <template #default="{ row }">{{ formatPrice(row.unitPrice) }}</template>
            </el-table-column>
          </el-table>
        </template>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.order-manage {
  padding: 0;
}
.search-card :deep(.el-form-item) {
  margin-bottom: 0;
}
</style>
```

**功能说明：**
- 搜索栏：支持按订单编号、用户ID、订单状态（下拉选择）筛选
- 数据表格：展示 ID、订单编号、用户ID、订单金额、状态标签（颜色映射）、支付时间、下单时间
- 操作按钮：详情（所有订单）、发货（仅 status=2 待发货）、退款（仅 status=1 已支付 或 status=2 待发货）
- 详情弹窗：El-Descriptions 展示订单基本信息 + El-Table 展示商品明细列表
- 分页：支持切换每页条数、跳转页码

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/admin/OrderManageView.vue
git commit -m "feat(frontend): add admin order management page with search, detail, ship and refund"
```

---

## Task 3: UserManageView（用户管理）

- [ ] **Step 1: 替换 `frontend/src/views/admin/UserManageView.vue`**

```vue
<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance } from 'element-plus'
import { getAdminUsers, getAdminUserDetail, updateUserStatus } from '@/api/admin/user'
import type { User } from '@/types/api'
import { formatDateTime } from '@/utils/format'

// 搜索表单
const searchFormRef = ref<FormInstance>()
const searchForm = reactive({
  username: '',
  phone: '',
  status: undefined as number | undefined,
  role: '',
})

const statusOptions = [
  { label: '启用', value: 1 },
  { label: '禁用', value: 0 },
]

const roleOptions = [
  { label: '普通用户', value: 'USER' },
  { label: '管理员', value: 'ADMIN' },
]

// 表格数据
const tableData = ref<User[]>([])
const loading = ref(false)
const pagination = reactive({
  current: 1,
  size: 10,
  total: 0,
})

// 用户详情弹窗
const detailVisible = ref(false)
const detailData = ref<User | null>(null)
const detailLoading = ref(false)

// 加载用户列表
async function fetchUsers() {
  loading.value = true
  try {
    const res: any = await getAdminUsers({
      pageNum: pagination.current,
      pageSize: pagination.size,
      username: searchForm.username || undefined,
      phone: searchForm.phone || undefined,
      status: searchForm.status ?? undefined,
      role: searchForm.role || undefined,
    })
    const page = res.data
    tableData.value = page.records
    pagination.total = page.total
    pagination.current = page.current
  } finally {
    loading.value = false
  }
}

// 搜索
function handleSearch() {
  pagination.current = 1
  fetchUsers()
}

// 重置搜索
function handleReset() {
  searchForm.username = ''
  searchForm.phone = ''
  searchForm.status = undefined
  searchForm.role = ''
  handleSearch()
}

// 分页变化
function handlePageChange(page: number) {
  pagination.current = page
  fetchUsers()
}

function handleSizeChange(size: number) {
  pagination.size = size
  pagination.current = 1
  fetchUsers()
}

// 查看用户详情
async function handleViewDetail(row: User) {
  detailVisible.value = true
  detailLoading.value = true
  try {
    const res: any = await getAdminUserDetail(row.id)
    detailData.value = res.data
  } finally {
    detailLoading.value = false
  }
}

// 切换用户状态（启用/禁用）
async function handleToggleStatus(row: User) {
  const newStatus = row.status === 1 ? 0 : 1
  const actionText = newStatus === 1 ? '启用' : '禁用'
  await ElMessageBox.confirm(
    `确认${actionText}用户 "${row.username}"？`,
    `${actionText}确认`,
    {
      confirmButtonText: `确认${actionText}`,
      cancelButtonText: '取消',
      type: 'warning',
    }
  )
  try {
    await updateUserStatus(row.id, newStatus)
    ElMessage.success(`${actionText}成功`)
    fetchUsers()
  } catch {
    // error handled by interceptor
  }
}

onMounted(() => {
  fetchUsers()
})
</script>

<template>
  <div class="user-manage">
    <el-card shadow="never" class="search-card">
      <el-form ref="searchFormRef" :model="searchForm" inline>
        <el-form-item label="用户名">
          <el-input
            v-model="searchForm.username"
            placeholder="请输入用户名"
            clearable
            style="width: 180px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input
            v-model="searchForm.phone"
            placeholder="请输入手机号"
            clearable
            style="width: 160px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select
            v-model="searchForm.status"
            placeholder="全部"
            clearable
            style="width: 120px"
          >
            <el-option
              v-for="item in statusOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="角色">
          <el-select
            v-model="searchForm.role"
            placeholder="全部"
            clearable
            style="width: 120px"
          >
            <el-option
              v-for="item in roleOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" style="margin-top: 16px">
      <el-table :data="tableData" v-loading="loading" stripe border style="width: 100%">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="username" label="用户名" width="140" show-overflow-tooltip />
        <el-table-column prop="nickname" label="昵称" width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.nickname || '-' }}</template>
        </el-table-column>
        <el-table-column prop="email" label="邮箱" width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.email || '-' }}</template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="140">
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column label="角色" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.role === 'ADMIN' ? 'danger' : 'info'" size="small">
              {{ row.role === 'ADMIN' ? '管理员' : '普通用户' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
              {{ row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="注册时间" width="180">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleViewDetail(row)">
              详情
            </el-button>
            <el-button
              :type="row.status === 1 ? 'warning' : 'success'"
              link
              size="small"
              @click="handleToggleStatus(row)"
            >
              {{ row.status === 1 ? '禁用' : '启用' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div style="margin-top: 16px; display: flex; justify-content: flex-end">
        <el-pagination
          v-model:current-page="pagination.current"
          v-model:page-size="pagination.size"
          :total="pagination.total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 用户详情弹窗 -->
    <el-dialog v-model="detailVisible" title="用户详情" width="500px" destroy-on-close>
      <div v-loading="detailLoading">
        <template v-if="detailData">
          <el-descriptions :column="1" border>
            <el-descriptions-item label="用户ID">{{ detailData.id }}</el-descriptions-item>
            <el-descriptions-item label="用户名">{{ detailData.username }}</el-descriptions-item>
            <el-descriptions-item label="昵称">{{ detailData.nickname || '-' }}</el-descriptions-item>
            <el-descriptions-item label="邮箱">{{ detailData.email || '-' }}</el-descriptions-item>
            <el-descriptions-item label="手机号">{{ detailData.phone || '-' }}</el-descriptions-item>
            <el-descriptions-item label="角色">
              <el-tag :type="detailData.role === 'ADMIN' ? 'danger' : 'info'" size="small">
                {{ detailData.role === 'ADMIN' ? '管理员' : '普通用户' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="detailData.status === 1 ? 'success' : 'danger'" size="small">
                {{ detailData.status === 1 ? '启用' : '禁用' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="注册时间">{{ formatDateTime(detailData.createTime) }}</el-descriptions-item>
            <el-descriptions-item label="更新时间">{{ formatDateTime(detailData.updateTime) }}</el-descriptions-item>
          </el-descriptions>
        </template>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.user-manage {
  padding: 0;
}
.search-card :deep(.el-form-item) {
  margin-bottom: 0;
}
</style>
```

**功能说明：**
- 搜索栏：支持按用户名、手机号、状态（启用/禁用下拉）、角色（USER/ADMIN下拉）筛选
- 数据表格：展示 ID、用户名、昵称、邮箱、手机号、角色标签（管理员=danger红色, 普通用户=info灰色）、状态标签（启用=success绿色, 禁用=danger红色）、注册时间
- 操作按钮：详情（El-Descriptions 展示完整用户信息）、启用/禁用切换（ElMessageBox 二次确认）
- 分页：与订单管理一致

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/admin/UserManageView.vue
git commit -m "feat(frontend): add admin user management page with search, detail and status toggle"
```

---

## Task 4: SeckillFormDialog（秒杀创建/编辑弹窗组件）

- [ ] **Step 1: 创建 `frontend/src/views/admin/SeckillFormDialog.vue`**

```vue
<script setup lang="ts">
import { ref, reactive, watch, computed } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import type { SeckillProduct } from '@/types/api'

const props = defineProps<{
  visible: boolean
  editData: SeckillProduct | null
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'submit', data: { productId: number; skuId: number; seckillPrice: number; totalStock: number; startTime: string; endTime: string }): void
}>()

const formRef = ref<FormInstance>()
const loading = ref(false)
const isEdit = computed(() => !!props.editData)

const form = reactive({
  productId: undefined as number | undefined,
  skuId: undefined as number | undefined,
  seckillPrice: undefined as number | undefined,
  totalStock: undefined as number | undefined,
  startTime: '' as string,
  endTime: '' as string,
})

const rules: FormRules = {
  productId: [{ required: true, message: '请输入商品ID', trigger: 'blur' }],
  skuId: [{ required: true, message: '请输入SKU ID', trigger: 'blur' }],
  seckillPrice: [{ required: true, message: '请输入秒杀价格', trigger: 'blur' }],
  totalStock: [{ required: true, message: '请输入库存数量', trigger: 'blur' }],
  startTime: [{ required: true, message: '请选择开始时间', trigger: 'change' }],
  endTime: [
    { required: true, message: '请选择结束时间', trigger: 'change' },
    {
      validator: (_rule: any, value: string, callback: any) => {
        if (value && form.startTime && new Date(value) <= new Date(form.startTime)) {
          callback(new Error('结束时间必须大于开始时间'))
        } else {
          callback()
        }
      },
      trigger: 'change',
    },
  ],
}

// 监听 visible 变化，编辑模式时填充表单
watch(
  () => props.visible,
  (val) => {
    if (val && props.editData) {
      form.productId = props.editData.productId
      form.skuId = props.editData.skuId
      form.seckillPrice = props.editData.seckillPrice
      form.totalStock = props.editData.totalStock
      form.startTime = props.editData.startTime
      form.endTime = props.editData.endTime
    } else if (val && !props.editData) {
      // 创建模式清空表单
      resetForm()
    }
  }
)

function resetForm() {
  form.productId = undefined
  form.skuId = undefined
  form.seckillPrice = undefined
  form.totalStock = undefined
  form.startTime = ''
  form.endTime = ''
  formRef.value?.resetFields()
}

function handleClose() {
  emit('update:visible', false)
  resetForm()
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  emit('submit', {
    productId: form.productId!,
    skuId: form.skuId!,
    seckillPrice: form.seckillPrice!,
    totalStock: form.totalStock!,
    startTime: form.startTime,
    endTime: form.endTime,
  })
}
</script>

<template>
  <el-dialog
    :model-value="visible"
    :title="isEdit ? '编辑秒杀活动' : '创建秒杀活动'"
    width="520px"
    destroy-on-close
    @close="handleClose"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
      <el-form-item label="商品ID" prop="productId">
        <el-input-number
          v-model="form.productId"
          :min="1"
          controls-position="right"
          placeholder="请输入商品ID"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="SKU ID" prop="skuId">
        <el-input-number
          v-model="form.skuId"
          :min="1"
          controls-position="right"
          placeholder="请输入SKU ID"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="秒杀价格" prop="seckillPrice">
        <el-input-number
          v-model="form.seckillPrice"
          :min="0"
          :precision="2"
          :step="0.01"
          controls-position="right"
          placeholder="请输入秒杀价格"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="库存数量" prop="totalStock">
        <el-input-number
          v-model="form.totalStock"
          :min="1"
          controls-position="right"
          placeholder="请输入库存数量"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="开始时间" prop="startTime">
        <el-date-picker
          v-model="form.startTime"
          type="datetime"
          placeholder="请选择开始时间"
          format="YYYY-MM-DD HH:mm:ss"
          value-format="YYYY-MM-DDTHH:mm:ss"
          style="width: 100%"
        />
      </el-form-item>
      <el-form-item label="结束时间" prop="endTime">
        <el-date-picker
          v-model="form.endTime"
          type="datetime"
          placeholder="请选择结束时间"
          format="YYYY-MM-DD HH:mm:ss"
          value-format="YYYY-MM-DDTHH:mm:ss"
          style="width: 100%"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="handleClose">取消</el-button>
      <el-button type="primary" :loading="loading" @click="handleSubmit">
        {{ isEdit ? '保存' : '创建' }}
      </el-button>
    </template>
  </el-dialog>
</template>
```

**功能说明：**
- 支持创建和编辑两种模式，通过 `editData` prop 区分
- 表单字段：productId（El-InputNumber）、skuId（El-InputNumber）、seckillPrice（El-InputNumber, precision=2）、totalStock（El-InputNumber）、startTime（ElDatePicker type=datetime）、endTime（ElDatePicker type=datetime）
- 校验：所有字段必填 + endTime > startTime
- 编辑模式打开时自动填充现有数据
- `value-format` 使用 ISO 格式 `YYYY-MM-DDTHH:mm:ss`，与后端 `LocalDateTime` 兼容

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/admin/SeckillFormDialog.vue
git commit -m "feat(frontend): add seckill create/edit form dialog with datetime validation"
```

---

## Task 5: SeckillManageView（秒杀管理）

- [ ] **Step 1: 替换 `frontend/src/views/admin/SeckillManageView.vue`**

```vue
<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getAdminSeckillList,
  createSeckill,
  updateSeckill,
  updateSeckillStatus,
  deleteSeckill,
} from '@/api/admin/seckill'
import type { SeckillRequest } from '@/api/admin/seckill'
import type { SeckillProduct } from '@/types/api'
import { formatPrice, formatDateTime } from '@/utils/format'
import SeckillFormDialog from './SeckillFormDialog.vue'

// 表格数据（秒杀列表非分页，一次性加载全部）
const tableData = ref<SeckillProduct[]>([])
const loading = ref(false)

// 弹窗控制
const dialogVisible = ref(false)
const editData = ref<SeckillProduct | null>(null)

// 秒杀状态映射
const seckillStatusMap: Record<number, { text: string; type: string }> = {
  0: { text: '未开始', type: 'info' },
  1: { text: '进行中', type: 'success' },
  2: { text: '已结束', type: 'warning' },
}

function getSeckillStatusText(status: number): string {
  return seckillStatusMap[status]?.text ?? '未知'
}

function getSeckillStatusType(status: number): string {
  return seckillStatusMap[status]?.type ?? 'info'
}

// 加载秒杀列表
async function fetchList() {
  loading.value = true
  try {
    const res: any = await getAdminSeckillList()
    tableData.value = res.data
  } finally {
    loading.value = false
  }
}

// 打开创建弹窗
function handleCreate() {
  editData.value = null
  dialogVisible.value = true
}

// 打开编辑弹窗
function handleEdit(row: SeckillProduct) {
  editData.value = row
  dialogVisible.value = true
}

// 提交创建/编辑
async function handleSubmit(data: SeckillRequest) {
  try {
    if (editData.value) {
      // 编辑模式
      await updateSeckill(editData.value.id, data)
      ElMessage.success('更新成功')
    } else {
      // 创建模式
      await createSeckill(data)
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch {
    // error handled by interceptor
  }
}

// 修改秒杀状态
async function handleStatusChange(row: SeckillProduct, newStatus: number) {
  await ElMessageBox.confirm(
    `确认将秒杀活动状态变更为 "${getSeckillStatusText(newStatus)}"？`,
    '状态变更确认',
    {
      confirmButtonText: '确认',
      cancelButtonText: '取消',
      type: 'warning',
    }
  )
  try {
    await updateSeckillStatus(row.id, newStatus)
    ElMessage.success('状态更新成功')
    fetchList()
  } catch {
    // error handled by interceptor
  }
}

// 删除秒杀活动
async function handleDelete(row: SeckillProduct) {
  await ElMessageBox.confirm(
    '确认删除该秒杀活动？此操作不可撤销。',
    '删除确认',
    {
      confirmButtonText: '确认删除',
      cancelButtonText: '取消',
      type: 'danger',
    }
  )
  try {
    await deleteSeckill(row.id)
    ElMessage.success('删除成功')
    fetchList()
  } catch {
    // error handled by interceptor
  }
}

onMounted(() => {
  fetchList()
})
</script>

<template>
  <div class="seckill-manage">
    <el-card shadow="never">
      <div style="margin-bottom: 16px; display: flex; justify-content: space-between; align-items: center">
        <span style="font-size: 16px; font-weight: 600">秒杀活动管理</span>
        <el-button type="primary" @click="handleCreate">创建秒杀活动</el-button>
      </div>

      <el-table :data="tableData" v-loading="loading" stripe border style="width: 100%">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="productId" label="商品ID" width="90" />
        <el-table-column prop="skuId" label="SKU ID" width="90" />
        <el-table-column label="秒杀价格" width="120" align="right">
          <template #default="{ row }">
            <span style="color: #f56c6c; font-weight: 600">{{ formatPrice(row.seckillPrice) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="totalStock" label="总库存" width="90" align="center" />
        <el-table-column prop="availableStock" label="可用库存" width="100" align="center" />
        <el-table-column label="开始时间" width="180">
          <template #default="{ row }">{{ formatDateTime(row.startTime) }}</template>
        </el-table-column>
        <el-table-column label="结束时间" width="180">
          <template #default="{ row }">{{ formatDateTime(row.endTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="getSeckillStatusType(row.status) as any" size="small">
              {{ getSeckillStatusText(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="240" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleEdit(row)">
              编辑
            </el-button>
            <el-dropdown trigger="click" @command="(cmd: number) => handleStatusChange(row, cmd)">
              <el-button type="warning" link size="small" style="margin-left: 8px">
                状态 <el-icon><arrow-down /></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item :command="0" :disabled="row.status === 0">
                    未开始
                  </el-dropdown-item>
                  <el-dropdown-item :command="1" :disabled="row.status === 1">
                    进行中
                  </el-dropdown-item>
                  <el-dropdown-item :command="2" :disabled="row.status === 2">
                    已结束
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <el-button type="danger" link size="small" @click="handleDelete(row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 秒杀创建/编辑弹窗 -->
    <SeckillFormDialog
      v-model:visible="dialogVisible"
      :edit-data="editData"
      @submit="handleSubmit"
    />
  </div>
</template>

<style scoped>
.seckill-manage {
  padding: 0;
}
</style>
```

**功能说明：**
- 顶部操作栏：标题 + "创建秒杀活动"按钮
- 数据表格：展示 ID、商品ID、SKU ID、秒杀价格（红色高亮）、总库存、可用库存、开始时间、结束时间、状态标签（未开始=info, 进行中=success, 已结束=warning）
- 操作列：
  - 编辑：打开 SeckillFormDialog 并填充现有数据
  - 状态切换：ElDropdown 菜单提供三个选项（未开始/进行中/已结束），当前状态置灰不可选，ElMessageBox 二次确认
  - 删除：ElMessageBox 危险类型确认
- 秒杀列表为非分页接口，一次加载全部数据
- 创建/编辑复用 SeckillFormDialog 组件，通过 `editData` prop 区分模式

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/admin/SeckillManageView.vue
git commit -m "feat(frontend): add admin seckill management page with CRUD and status dropdown"
```

---

## Task 6: 类型补充（OrderItemVO 适配后端 OrderItem 实体）

- [ ] **Step 1: 检查并补充类型定义**

后端 `OrderItem` 实体没有 `totalPrice` 字段（仅有 `unitPrice * quantity`）。检查 `types/api.ts` 中 `OrderItemVO` 是否需要调整。

当前 `types/api.ts` 中的 `OrderItemVO` 已包含 `totalPrice` 字段。后端实际返回的 `OrderItem` 不含此字段，但前端在订单详情弹窗中只使用 `unitPrice`，因此**无需修改类型定义**。当 API 返回缺少 `totalPrice` 时，TypeScript 不会报错（因为字段可选或使用时做安全处理）。

> **注意：** 如果后续后端在 OrderItem 中增加 `totalPrice` 字段，前端类型已提前兼容。

- [ ] **Step 2: 无需额外 Commit**

---

## Task 7: 验证运行

- [ ] **Step 1: 确认后端服务运行**

```bash
curl -s http://localhost:8080/api/categories/tree | head -c 100
```

Expected: 返回 JSON 数据（非连接错误）。

- [ ] **Step 2: 启动前端开发服务器**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend
npm run dev
```

Expected: `VITE v5.x.x ready in Xms`

- [ ] **Step 3: 功能验证**

使用管理员账号登录后，逐个验证以下页面：

1. **订单管理** (`/admin/orders`)
   - 页面加载 → 表格显示订单数据（或空状态）
   - 搜索：输入订单编号 → 点击搜索 → 表格筛选
   - 搜索：选择订单状态 → 点击搜索 → 表格筛选
   - 重置：清空搜索条件
   - 分页：切换页码、切换每页条数
   - 详情：点击"详情"按钮 → 弹窗展示订单信息 + 商品明细
   - 发货：对 status=2 的订单点击"发货" → 确认框 → 成功提示
   - 退款：对 status=1/2 的订单点击"退款" → 确认框 → 成功提示

2. **用户管理** (`/admin/users`)
   - 页面加载 → 表格显示用户数据
   - 搜索：输入用户名、手机号、选择状态/角色
   - 详情：点击"详情"按钮 → 弹窗展示用户完整信息
   - 启用/禁用：点击按钮 → 确认框 → 成功后状态标签变化
   - 分页正常工作

3. **秒杀管理** (`/admin/seckill`)
   - 页面加载 → 表格显示秒杀活动列表
   - 创建：点击"创建秒杀活动" → 弹窗 → 填写表单 → 提交 → 成功提示 → 刷新列表
   - 编辑：点击"编辑" → 弹窗预填数据 → 修改 → 保存 → 成功
   - 状态切换：点击状态下拉 → 选择新状态 → 确认 → 成功
   - 删除：点击"删除" → 确认框 → 成功 → 列表刷新
   - 表单校验：结束时间早于开始时间 → 提示错误

在终端按 `Ctrl+C` 停止开发服务器。

- [ ] **Step 4: 最终 Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add -A frontend/
git commit -m "feat(frontend): complete Phase 7 - admin order, user, and seckill management"
```

---

## Phase 7 完成标志

- [ ] `frontend/src/api/admin/order.ts` — 5 个 API 函数（list, detail, items, ship, refund）
- [ ] `frontend/src/api/admin/user.ts` — 3 个 API 函数（list, detail, updateStatus）
- [ ] `frontend/src/api/admin/seckill.ts` — 6 个 API 函数（list, detail, create, update, updateStatus, delete）
- [ ] `frontend/src/views/admin/OrderManageView.vue` — 订单列表 + 搜索 + 分页 + 详情弹窗 + 发货/退款
- [ ] `frontend/src/views/admin/UserManageView.vue` — 用户列表 + 搜索 + 分页 + 详情弹窗 + 启用/禁用
- [ ] `frontend/src/views/admin/SeckillFormDialog.vue` — 秒杀创建/编辑表单弹窗（ElDatePicker datetime + endTime > startTime 校验）
- [ ] `frontend/src/views/admin/SeckillManageView.vue` — 秒杀列表 + 创建/编辑/删除/状态下拉切换
- [ ] TypeScript 编译无错误
- [ ] 所有页面可在浏览器中正常访问和操作

---

## Phase 7 总结

Phase 7 完成了管理端的三个核心管理模块，产出包括：

- **API 层** — 14 个管理端 API 函数，覆盖订单（5）、用户（3）、秒杀（6）全部管理操作
- **订单管理** — 分页查询 + 多条件搜索 + El-Descriptions 详情弹窗 + El-Table 商品明细 + 发货/退款操作（按钮按 status 条件显示）+ ElMessageBox 二次确认
- **用户管理** — 分页查询 + 四维筛选（用户名/手机号/状态/角色）+ 角色标签 + 状态标签 + 启用/禁用切换
- **秒杀管理** — 全量列表加载 + SeckillFormDialog 弹窗复用（创建/编辑共用）+ ElDropdown 状态切换（三种状态）+ 删除确认 + ElDatePicker datetime 格式兼容后端 LocalDateTime
- **组件化** — SeckillFormDialog 独立为可复用组件，通过 props/events 与父页面解耦
