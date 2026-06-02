# Frontend Phase 6: 管理端仪表盘 + 商品/分类管理 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现管理端仪表盘（ECharts 图表）、商品管理（CRUD + 图片上传）、分类管理（树形 CRUD）
**Architecture:** 管理端使用 AdminLayout 侧边栏布局。仪表盘使用 ECharts 渲染折线图/饼图。商品管理使用 ElTable + ElDialog 表单。图片上传通过 multipart/form-data 调用后端接口。
**Tech Stack:** Vue 3 + TypeScript + Element Plus + Pinia + Axios + ECharts 5

**Project Root:** `D:/AppCode/langchain/ecommerce-platform`
**Frontend Root:** `D:/AppCode/langchain/ecommerce-platform/frontend`
**Prerequisite:** `npm install echarts` (add this as first step)

---

## File Structure

```
frontend/src/
  api/
    request.ts                       (existing)
    auth.ts                          (existing)
    product.ts                       (existing)
    admin/
      dashboard.ts                   (new) -- dashboard API
      product.ts                     (new) -- admin product CRUD + upload
      category.ts                    (new) -- category CRUD
  types/
    api.ts                           (modify) -- add Category interface
  views/
    admin/
      DashboardView.vue              (replace placeholder)
      ProductListView.vue           (replace placeholder)
      ProductFormView.vue            (replace placeholder)
      CategoryManageView.vue         (replace placeholder)
```

---

## Backend APIs (all require ADMIN role + Bearer token)

### Dashboard
| Method | Path | Query Params | Response |
|--------|------|-------------|----------|
| GET | `/api/admin/dashboard/overview` | — | `Result<DashboardOverviewVO>` |
| GET | `/api/admin/dashboard/sales-trend` | `days` (default 7) | `Result<List<SalesTrendVO>>` |
| GET | `/api/admin/dashboard/top-products` | `limit` (default 10) | `Result<List<TopProductVO>>` |
| GET | `/api/admin/dashboard/order-status` | — | `Result<List<OrderStatusVO>>` |
| GET | `/api/admin/dashboard/user-registration-trend` | `days` (default 7) | `Result<List<UserRegistrationTrendVO>>` |

### Product Management
| Method | Path | Params / Body | Response |
|--------|------|---------------|----------|
| GET | `/api/admin/products` | `pageNum, pageSize, name?, categoryId?, status?` | `Result<PageResult<Product>>` |
| POST | `/api/admin/products` | body: `{name, categoryId, mainImage, images:[], description, price, status:0, skuList:[{skuName, price, stock}]}` | `Result<Long>` |
| PUT | `/api/admin/products/{id}` | body: `{name?, categoryId?, mainImage?, images?, description?, price?, status?, skuList?}` | `Result<void>` |
| PUT | `/api/admin/products/{id}/status` | body: `{status: 0/1}` | `Result<void>` |
| DELETE | `/api/admin/products/{id}` | — | `Result<void>` |
| POST | `/api/admin/products/upload` | multipart file | `Result<String>` (image URL) |

### Category Management
| Method | Path | Params / Body | Response |
|--------|------|---------------|----------|
| GET | `/api/categories/list` | — | `Result<List<Category>>` (flat list, NOT tree) |
| POST | `/api/categories` | body: `{parentId, name, icon, sort}` | `Result<void>` |
| PUT | `/api/categories/{id}` | body: `{parentId, name, icon, sort}` | `Result<void>` |
| DELETE | `/api/categories/{id}` | — | `Result<void>` |
| PUT | `/api/categories/{id}/status` | query: `status` (1 or 0) | `Result<void>` |

---

### Task 0: Install ECharts

- [ ] **Step 1: Install echarts dependency**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend && npm install echarts
```

- [ ] **Step 2: Verify installation**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend && node -e "const echarts = require('echarts'); console.log('ECharts version:', echarts.version)"
```

Expected output: `ECharts version: 5.x.x`

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/package.json frontend/package-lock.json
git commit -m "chore(frontend): install echarts 5 for admin dashboard charts"
```

---

### Task 1: API Layer + Type Addition

Create three admin API modules and add the `Category` interface to `types/api.ts`.

- [ ] **Step 1: Add Category interface to types/api.ts**

Append the following at the end of `frontend/src/types/api.ts` (before the last empty line if any):

```typescript
/** 分类（扁平结构，用于管理端） */
export interface Category {
  id: number
  parentId: number
  name: string
  icon: string | null
  sort: number
  status: number
  createTime: string
}
```

- [ ] **Step 2: Create `frontend/src/api/admin/dashboard.ts`**

```typescript
import request from '../request'
import type { Result } from '@/types/api'
import type {
  DashboardOverviewVO,
  SalesTrendVO,
  TopProductVO,
  OrderStatusVO,
  UserRegistrationTrendVO,
} from '@/types/api'

/** 获取仪表盘概览数据 */
export function getDashboardOverview(): Promise<Result<DashboardOverviewVO>> {
  return request.get('/api/admin/dashboard/overview')
}

/** 获取销售趋势 */
export function getSalesTrend(days: number = 7): Promise<Result<SalesTrendVO[]>> {
  return request.get('/api/admin/dashboard/sales-trend', { params: { days } })
}

/** 获取商品销量排行 */
export function getTopProducts(limit: number = 10): Promise<Result<TopProductVO[]>> {
  return request.get('/api/admin/dashboard/top-products', { params: { limit } })
}

/** 获取订单状态分布 */
export function getOrderStatusDistribution(): Promise<Result<OrderStatusVO[]>> {
  return request.get('/api/admin/dashboard/order-status')
}

/** 获取用户注册趋势 */
export function getUserRegistrationTrend(days: number = 7): Promise<Result<UserRegistrationTrendVO[]>> {
  return request.get('/api/admin/dashboard/user-registration-trend', { params: { days } })
}
```

- [ ] **Step 3: Create `frontend/src/api/admin/product.ts`**

```typescript
import request from '../request'
import type { Result, PageResult, Product } from '@/types/api'

/** 商品列表查询参数 */
export interface AdminProductListParams {
  pageNum?: number
  pageSize?: number
  name?: string
  categoryId?: number
  status?: number
}

/** 创建/编辑商品 SKU 项 */
export interface ProductSkuDTO {
  skuName: string
  price: number
  stock: number
}

/** 创建商品请求体 */
export interface CreateProductRequest {
  name: string
  categoryId: number
  mainImage: string
  images: string[]
  description: string
  price: number
  status: number
  skuList: ProductSkuDTO[]
}

/** 更新商品请求体（所有字段可选） */
export interface UpdateProductRequest {
  name?: string
  categoryId?: number
  mainImage?: string
  images?: string[]
  description?: string
  price?: number
  status?: number
  skuList?: ProductSkuDTO[]
}

/** 获取商品列表（管理端） */
export function getAdminProductList(params: AdminProductListParams): Promise<Result<PageResult<Product>>> {
  return request.get('/api/admin/products', { params })
}

/** 创建商品 */
export function createProduct(data: CreateProductRequest): Promise<Result<number>> {
  return request.post('/api/admin/products', data)
}

/** 更新商品 */
export function updateProduct(id: number, data: UpdateProductRequest): Promise<Result<void>> {
  return request.put(`/api/admin/products/${id}`, data)
}

/** 更新商品状态（上架/下架） */
export function updateProductStatus(id: number, status: number): Promise<Result<void>> {
  return request.put(`/api/admin/products/${id}/status`, { status })
}

/** 删除商品 */
export function deleteProduct(id: number): Promise<Result<void>> {
  return request.delete(`/api/admin/products/${id}`)
}

/** 上传商品图片 */
export function uploadProductImage(file: File): Promise<Result<string>> {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/api/admin/products/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}
```

- [ ] **Step 4: Create `frontend/src/api/admin/category.ts`**

```typescript
import request from '../request'
import type { Result } from '@/types/api'
import type { Category } from '@/types/api'

/** 创建/更新分类请求体 */
export interface CategoryRequest {
  parentId: number
  name: string
  icon: string
  sort: number
}

/** 获取分类列表（扁平） */
export function getCategoryList(): Promise<Result<Category[]>> {
  return request.get('/api/categories/list')
}

/** 创建分类 */
export function createCategory(data: CategoryRequest): Promise<Result<void>> {
  return request.post('/api/categories', data)
}

/** 更新分类 */
export function updateCategory(id: number, data: CategoryRequest): Promise<Result<void>> {
  return request.put(`/api/categories/${id}`, data)
}

/** 删除分类 */
export function deleteCategory(id: number): Promise<Result<void>> {
  return request.delete(`/api/categories/${id}`)
}

/** 更新分类状态（启用/禁用） */
export function updateCategoryStatus(id: number, status: number): Promise<Result<void>> {
  return request.put(`/api/categories/${id}/status`, null, { params: { status } })
}
```

- [ ] **Step 5: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/types/api.ts frontend/src/api/admin/dashboard.ts frontend/src/api/admin/product.ts frontend/src/api/admin/category.ts
git commit -m "feat(frontend): add admin API modules for dashboard, product CRUD, and category CRUD"
```

---

### Task 2: DashboardView (管理仪表盘)

Replace the placeholder `frontend/src/views/admin/DashboardView.vue` with a full dashboard featuring:
- 4 stat cards (totalUsers, totalOrders, totalSales, todayOrders)
- Sales trend line chart with dual Y-axis (ECharts)
- Top products table
- Order status pie chart (ECharts)
- User registration trend line chart (ECharts)

- [ ] **Step 1: Implement DashboardView**

Replace `frontend/src/views/admin/DashboardView.vue`:

```vue
<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, nextTick } from 'vue'
import * as echarts from 'echarts'
import { User, ShoppingCart, Money, Timer } from '@element-plus/icons-vue'
import {
  getDashboardOverview,
  getSalesTrend,
  getTopProducts,
  getOrderStatusDistribution,
  getUserRegistrationTrend,
} from '@/api/admin/dashboard'
import type {
  DashboardOverviewVO,
  SalesTrendVO,
  TopProductVO,
  OrderStatusVO,
  UserRegistrationTrendVO,
} from '@/types/api'
import { formatPrice } from '@/utils/format'

// --- Overview data ---
const overview = ref<DashboardOverviewVO>({
  totalUsers: 0,
  totalOrders: 0,
  totalSales: 0,
  todayOrders: 0,
  todaySales: 0,
})
const overviewLoading = ref(false)

// --- Sales trend ---
const salesTrendData = ref<SalesTrendVO[]>([])
const salesChartRef = ref<HTMLDivElement | null>(null)
let salesChart: echarts.ECharts | null = null

// --- Top products ---
const topProducts = ref<TopProductVO[]>([])
const topProductsLoading = ref(false)

// --- Order status distribution ---
const orderStatusData = ref<OrderStatusVO[]>([])
const orderStatusChartRef = ref<HTMLDivElement | null>(null)
let orderStatusChart: echarts.ECharts | null = null

// --- User registration trend ---
const userRegTrendData = ref<UserRegistrationTrendVO[]>([])
const userRegChartRef = ref<HTMLDivElement | null>(null)
let userRegChart: echarts.ECharts | null = null

const loading = ref(false)

async function fetchOverview() {
  overviewLoading.value = true
  try {
    const res = await getDashboardOverview() as any
    overview.value = res.data || overview.value
  } catch {
    // error handled by interceptor
  } finally {
    overviewLoading.value = false
  }
}

async function fetchSalesTrend() {
  try {
    const res = await getSalesTrend(7) as any
    salesTrendData.value = res.data || []
    await nextTick()
    renderSalesChart()
  } catch {
    // error handled by interceptor
  }
}

async function fetchTopProducts() {
  topProductsLoading.value = true
  try {
    const res = await getTopProducts(10) as any
    topProducts.value = res.data || []
  } catch {
    // error handled by interceptor
  } finally {
    topProductsLoading.value = false
  }
}

async function fetchOrderStatus() {
  try {
    const res = await getOrderStatusDistribution() as any
    orderStatusData.value = res.data || []
    await nextTick()
    renderOrderStatusChart()
  } catch {
    // error handled by interceptor
  }
}

async function fetchUserRegTrend() {
  try {
    const res = await getUserRegistrationTrend(7) as any
    userRegTrendData.value = res.data || []
    await nextTick()
    renderUserRegChart()
  } catch {
    // error handled by interceptor
  }
}

function renderSalesChart() {
  if (!salesChartRef.value) return
  salesChart = echarts.init(salesChartRef.value)
  const dates = salesTrendData.value.map((d) => d.date)
  const orderCounts = salesTrendData.value.map((d) => d.orderCount)
  const salesAmounts = salesTrendData.value.map((d) => d.salesAmount)

  salesChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['订单数', '销售额'] },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: { type: 'category', boundaryGap: false, data: dates },
    yAxis: [
      { type: 'value', name: '订单数', position: 'left' },
      { type: 'value', name: '销售额 (元)', position: 'right' },
    ],
    series: [
      {
        name: '订单数',
        type: 'line',
        data: orderCounts,
        smooth: true,
        yAxisIndex: 0,
        itemStyle: { color: '#409eff' },
        areaStyle: { color: 'rgba(64,158,255,0.1)' },
      },
      {
        name: '销售额',
        type: 'line',
        data: salesAmounts,
        smooth: true,
        yAxisIndex: 1,
        itemStyle: { color: '#67c23a' },
        areaStyle: { color: 'rgba(103,194,58,0.1)' },
      },
    ],
  })
}

function renderOrderStatusChart() {
  if (!orderStatusChartRef.value) return
  orderStatusChart = echarts.init(orderStatusChartRef.value)
  const pieData = orderStatusData.value.map((d) => ({
    name: d.statusName,
    value: d.count,
  }))

  orderStatusChart.setOption({
    tooltip: { trigger: 'item', formatter: '{a} <br/>{b}: {c} ({d}%)' },
    legend: { orient: 'vertical', left: 'left', top: 'middle' },
    series: [
      {
        name: '订单状态',
        type: 'pie',
        radius: ['40%', '70%'],
        center: ['60%', '50%'],
        avoidLabelOverlap: false,
        label: { show: false, position: 'center' },
        emphasis: {
          label: { show: true, fontSize: 16, fontWeight: 'bold' },
        },
        labelLine: { show: false },
        data: pieData,
      },
    ],
  })
}

function renderUserRegChart() {
  if (!userRegChartRef.value) return
  userRegChart = echarts.init(userRegChartRef.value)
  const dates = userRegTrendData.value.map((d) => d.date)
  const counts = userRegTrendData.value.map((d) => d.count)

  userRegChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: { type: 'category', boundaryGap: false, data: dates },
    yAxis: { type: 'value', name: '注册人数' },
    series: [
      {
        name: '新增注册',
        type: 'line',
        data: counts,
        smooth: true,
        itemStyle: { color: '#e6a23c' },
        areaStyle: { color: 'rgba(230,162,60,0.15)' },
      },
    ],
  })
}

function handleResize() {
  salesChart?.resize()
  orderStatusChart?.resize()
  userRegChart?.resize()
}

onMounted(() => {
  loading.value = true
  Promise.all([
    fetchOverview(),
    fetchSalesTrend(),
    fetchTopProducts(),
    fetchOrderStatus(),
    fetchUserRegTrend(),
  ]).finally(() => {
    loading.value = false
  })
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  salesChart?.dispose()
  orderStatusChart?.dispose()
  userRegChart?.dispose()
})
</script>

<template>
  <div v-loading="loading" class="dashboard-page">
    <!-- Stat Cards -->
    <el-row :gutter="20" class="stat-row">
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card stat-card--blue">
          <div class="stat-card__content">
            <div class="stat-card__icon">
              <el-icon :size="32"><User /></el-icon>
            </div>
            <div class="stat-card__info">
              <p class="stat-card__label">总用户数</p>
              <p class="stat-card__value">{{ overview.totalUsers.toLocaleString() }}</p>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card stat-card--green">
          <div class="stat-card__content">
            <div class="stat-card__icon">
              <el-icon :size="32"><ShoppingCart /></el-icon>
            </div>
            <div class="stat-card__info">
              <p class="stat-card__label">总订单数</p>
              <p class="stat-card__value">{{ overview.totalOrders.toLocaleString() }}</p>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card stat-card--orange">
          <div class="stat-card__content">
            <div class="stat-card__icon">
              <el-icon :size="32"><Money /></el-icon>
            </div>
            <div class="stat-card__info">
              <p class="stat-card__label">总销售额</p>
              <p class="stat-card__value">{{ formatPrice(overview.totalSales) }}</p>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card stat-card--purple">
          <div class="stat-card__content">
            <div class="stat-card__icon">
              <el-icon :size="32"><Timer /></el-icon>
            </div>
            <div class="stat-card__info">
              <p class="stat-card__label">今日订单</p>
              <p class="stat-card__value">{{ overview.todayOrders.toLocaleString() }}</p>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <!-- Sales Trend Chart (full width) -->
    <el-card shadow="hover" class="chart-card">
      <template #header>
        <span class="chart-card__title">销售趋势（近7天）</span>
      </template>
      <div ref="salesChartRef" class="chart-container" />
    </el-card>

    <!-- Bottom Row: Top Products + Order Status Pie + User Registration Trend -->
    <el-row :gutter="20">
      <el-col :span="10">
        <el-card shadow="hover" class="chart-card">
          <template #header>
            <span class="chart-card__title">商品销量排行 TOP 10</span>
          </template>
          <el-table
            v-loading="topProductsLoading"
            :data="topProducts"
            stripe
            size="small"
            max-height="360"
          >
            <el-table-column type="index" label="#" width="40" />
            <el-table-column prop="productName" label="商品名称" min-width="120" show-overflow-tooltip />
            <el-table-column prop="totalQuantity" label="销量" width="80" align="right" />
            <el-table-column label="销售额" width="100" align="right">
              <template #default="{ row }">
                {{ formatPrice(row.totalAmount) }}
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="7">
        <el-card shadow="hover" class="chart-card">
          <template #header>
            <span class="chart-card__title">订单状态分布</span>
          </template>
          <div ref="orderStatusChartRef" class="chart-container" />
        </el-card>
      </el-col>
      <el-col :span="7">
        <el-card shadow="hover" class="chart-card">
          <template #header>
            <span class="chart-card__title">用户注册趋势（近7天）</span>
          </template>
          <div ref="userRegChartRef" class="chart-container" />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.dashboard-page {
  width: 100%;
}

.stat-row {
  margin-bottom: 20px;
}

.stat-card {
  border-radius: 8px;
  border: none;
}

.stat-card__content {
  display: flex;
  align-items: center;
  gap: 16px;
}

.stat-card__icon {
  width: 56px;
  height: 56px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.stat-card__info {
  flex: 1;
  min-width: 0;
}

.stat-card__label {
  font-size: 14px;
  color: #909399;
  margin-bottom: 4px;
}

.stat-card__value {
  font-size: 24px;
  font-weight: 700;
  color: #303133;
}

/* Card colors */
.stat-card--blue .stat-card__icon {
  background: rgba(64, 158, 255, 0.1);
  color: #409eff;
}

.stat-card--green .stat-card__icon {
  background: rgba(103, 194, 58, 0.1);
  color: #67c23a;
}

.stat-card--orange .stat-card__icon {
  background: rgba(230, 162, 60, 0.1);
  color: #e6a23c;
}

.stat-card--purple .stat-card__icon {
  background: rgba(144, 116, 204, 0.1);
  color: #9074cc;
}

/* Chart cards */
.chart-card {
  margin-bottom: 20px;
  border-radius: 8px;
}

.chart-card__title {
  font-size: 16px;
  font-weight: 600;
  color: #303133;
}

.chart-container {
  width: 100%;
  height: 360px;
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/admin/DashboardView.vue
git commit -m "feat(frontend): implement DashboardView with stat cards, sales trend, top products, order status pie, and user registration charts"
```

---

### Task 3: ProductListView (商品管理列表)

Replace the placeholder `frontend/src/views/admin/ProductListView.vue` with a full product management page featuring:
- Filter bar: name input, category select, status select, "Create Product" button
- ElTable: ID, mainImage thumbnail, name, price, status (ElTag), saleCount, createTime, actions (edit/delete/toggle status)
- Pagination

- [ ] **Step 1: Implement ProductListView**

Replace `frontend/src/views/admin/ProductListView.vue`:

```vue
<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { Product } from '@/types/api'
import { getAdminProductList, deleteProduct, updateProductStatus } from '@/api/admin/product'
import { getCategoryList } from '@/api/admin/category'
import type { Category } from '@/types/api'
import { formatPrice, formatDateTime } from '@/utils/format'
import { resolveImageUrl, PLACEHOLDER_IMAGE } from '@/utils/image'

const router = useRouter()

// --- Filter state ---
const filterName = ref('')
const filterCategoryId = ref<number | undefined>(undefined)
const filterStatus = ref<number | undefined>(undefined)
const categories = ref<Category[]>([])

// --- Table state ---
const products = ref<Product[]>([])
const total = ref(0)
const loading = ref(false)

// --- Pagination ---
const currentPage = ref(1)
const pageSize = ref(10)

async function fetchCategories() {
  try {
    const res = await getCategoryList() as any
    categories.value = res.data || []
  } catch {
    // error handled by interceptor
  }
}

async function fetchProducts() {
  loading.value = true
  try {
    const res = await getAdminProductList({
      pageNum: currentPage.value,
      pageSize: pageSize.value,
      name: filterName.value || undefined,
      categoryId: filterCategoryId.value,
      status: filterStatus.value,
    }) as any
    products.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch {
    // error handled by interceptor
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  currentPage.value = 1
  fetchProducts()
}

function handleReset() {
  filterName.value = ''
  filterCategoryId.value = undefined
  filterStatus.value = undefined
  currentPage.value = 1
  fetchProducts()
}

function handlePageChange(page: number) {
  currentPage.value = page
  fetchProducts()
}

function handleSizeChange(size: number) {
  pageSize.value = size
  currentPage.value = 1
  fetchProducts()
}

function handleCreate() {
  router.push('/admin/products/create')
}

function handleEdit(row: Product) {
  router.push(`/admin/products/edit/${row.id}`)
}

async function handleToggleStatus(row: Product) {
  const newStatus = row.status === 1 ? 0 : 1
  const actionText = newStatus === 1 ? '上架' : '下架'
  try {
    await ElMessageBox.confirm(`确认${actionText}商品「${row.name}」？`, '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    })
    await updateProductStatus(row.id, newStatus)
    ElMessage.success(`${actionText}成功`)
    fetchProducts()
  } catch {
    // cancelled or error
  }
}

async function handleDelete(row: Product) {
  try {
    await ElMessageBox.confirm(`确认删除商品「${row.name}」？删除后不可恢复。`, '警告', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'error',
    })
    await deleteProduct(row.id)
    ElMessage.success('删除成功')
    // If current page is empty after delete, go to previous page
    if (products.value.length === 1 && currentPage.value > 1) {
      currentPage.value -= 1
    }
    fetchProducts()
  } catch {
    // cancelled or error
  }
}

function getStatusTagType(status: number): 'success' | 'info' {
  return status === 1 ? 'success' : 'info'
}

function getStatusText(status: number): string {
  return status === 1 ? '已上架' : '已下架'
}

onMounted(() => {
  fetchCategories()
  fetchProducts()
})
</script>

<template>
  <div class="product-manage-page">
    <!-- Filter Bar -->
    <el-card shadow="hover" class="filter-card">
      <el-row :gutter="16" align="middle">
        <el-col :span="5">
          <el-input
            v-model="filterName"
            placeholder="商品名称"
            clearable
            @keyup.enter="handleSearch"
          />
        </el-col>
        <el-col :span="4">
          <el-select
            v-model="filterCategoryId"
            placeholder="选择分类"
            clearable
            style="width: 100%"
          >
            <el-option
              v-for="cat in categories"
              :key="cat.id"
              :label="cat.name"
              :value="cat.id"
            />
          </el-select>
        </el-col>
        <el-col :span="3">
          <el-select
            v-model="filterStatus"
            placeholder="状态"
            clearable
            style="width: 100%"
          >
            <el-option label="已上架" :value="1" />
            <el-option label="已下架" :value="0" />
          </el-select>
        </el-col>
        <el-col :span="6">
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-col>
        <el-col :span="6" style="text-align: right">
          <el-button type="primary" @click="handleCreate">创建商品</el-button>
        </el-col>
      </el-row>
    </el-card>

    <!-- Product Table -->
    <el-card shadow="hover" class="table-card">
      <el-table
        v-loading="loading"
        :data="products"
        stripe
        border
        style="width: 100%"
      >
        <el-table-column prop="id" label="ID" width="70" align="center" />
        <el-table-column label="主图" width="80" align="center">
          <template #default="{ row }">
            <el-image
              :src="resolveImageUrl(row.mainImage) || PLACEHOLDER_IMAGE"
              fit="cover"
              style="width: 50px; height: 50px; border-radius: 4px"
            >
              <template #error>
                <div style="width:50px;height:50px;display:flex;align-items:center;justify-content:center;background:#f5f7fa;color:#c0c4cc">
                  <el-icon><Picture /></el-icon>
                </div>
              </template>
            </el-image>
          </template>
        </el-table-column>
        <el-table-column prop="name" label="商品名称" min-width="180" show-overflow-tooltip />
        <el-table-column label="价格" width="100" align="right">
          <template #default="{ row }">
            {{ formatPrice(row.price) }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="getStatusTagType(row.status)" size="small">
              {{ getStatusText(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="saleCount" label="销量" width="80" align="right" />
        <el-table-column label="创建时间" width="170" align="center">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" align="center" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button
              text
              :type="row.status === 1 ? 'warning' : 'success'"
              size="small"
              @click="handleToggleStatus(row)"
            >
              {{ row.status === 1 ? '下架' : '上架' }}
            </el-button>
            <el-button text type="danger" size="small" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- Pagination -->
      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.product-manage-page {
  width: 100%;
}

.filter-card {
  margin-bottom: 16px;
  border-radius: 8px;
}

.table-card {
  border-radius: 8px;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
  padding-top: 16px;
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/admin/ProductListView.vue
git commit -m "feat(frontend): implement ProductListView with filters, product table, pagination, and CRUD actions"
```

---

### Task 4: ProductFormView (商品创建/编辑表单)

Replace the placeholder `frontend/src/views/admin/ProductFormView.vue` with a full form page featuring:
- Create vs edit mode detection via route path (`create` vs `edit/:id`)
- ElForm with validation: name, categoryId, mainImage (upload), images (upload multiple), description (textarea), price, status switch
- Dynamic SKU list: add/remove rows with skuName/price/stock
- ElUpload with custom `http-request` calling `/api/admin/products/upload`
- On create: POST; on edit: load existing product detail then PUT

- [ ] **Step 1: Implement ProductFormView**

Replace `frontend/src/views/admin/ProductFormView.vue`:

```vue
<script setup lang="ts">
import { ref, computed, onMounted, reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import type { UploadRequestOptions } from 'element-plus'
import type { ProductDetail, SkuItem } from '@/types/api'
import { getProductDetail } from '@/api/product'
import {
  createProduct,
  updateProduct,
  uploadProductImage,
  type ProductSkuDTO,
} from '@/api/admin/product'
import { getCategoryList } from '@/api/admin/category'
import type { Category } from '@/types/api'
import { resolveImageUrl } from '@/utils/image'
import type { FormInstance, FormRules } from 'element-plus'

const route = useRoute()
const router = useRouter()
const formRef = ref<FormInstance>()

// Detect create vs edit mode
const isEditMode = computed(() => route.path.startsWith('/admin/products/edit'))
const productId = computed(() => {
  const id = route.params.id as string
  return id ? Number(id) : 0
})

const submitting = ref(false)
const pageLoading = ref(false)
const categories = ref<Category[]>([])

// --- Form data ---
interface SkuRow {
  skuName: string
  price: number
  stock: number
}

const form = reactive({
  name: '',
  categoryId: undefined as number | undefined,
  mainImage: '',
  images: [] as string[],
  description: '',
  price: 0,
  status: 0,
})
const skuList = ref<SkuRow[]>([
  { skuName: '', price: 0, stock: 0 },
])

// --- Validation rules ---
const rules: FormRules = {
  name: [{ required: true, message: '请输入商品名称', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请输入分类ID', trigger: 'blur' }],
  price: [{ required: true, message: '请输入商品价格', trigger: 'blur' }],
}

// --- Image upload handlers ---
const mainImageUploading = ref(false)
const imagesUploading = ref(false)

async function handleMainImageUpload(options: UploadRequestOptions) {
  mainImageUploading.value = true
  try {
    const res = await uploadProductImage(options.file) as any
    form.mainImage = res.data || ''
    ElMessage.success('主图上传成功')
  } catch {
    ElMessage.error('主图上传失败')
  } finally {
    mainImageUploading.value = false
  }
}

async function handleImagesUpload(options: UploadRequestOptions) {
  imagesUploading.value = true
  try {
    const res = await uploadProductImage(options.file) as any
    const url = res.data || ''
    if (url) {
      form.images.push(url)
      ElMessage.success('图片上传成功')
    }
  } catch {
    ElMessage.error('图片上传失败')
  } finally {
    imagesUploading.value = false
  }
}

function removeImage(index: number) {
  form.images.splice(index, 1)
}

// --- SKU list ---
function addSkuRow() {
  skuList.value.push({ skuName: '', price: 0, stock: 0 })
}

function removeSkuRow(index: number) {
  if (skuList.value.length > 1) {
    skuList.value.splice(index, 1)
  }
}

// --- Form submission ---
async function handleSubmit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    ElMessage.warning('请填写必填字段')
    return
  }

  submitting.value = true
  try {
    const skuDTOs: ProductSkuDTO[] = skuList.value
      .filter((s) => s.skuName.trim())
      .map((s) => ({
        skuName: s.skuName,
        price: Number(s.price) || 0,
        stock: Number(s.stock) || 0,
      }))

    if (isEditMode.value) {
      await updateProduct(productId.value, {
        name: form.name,
        categoryId: form.categoryId,
        mainImage: form.mainImage,
        images: form.images,
        description: form.description,
        price: Number(form.price) || 0,
        status: form.status,
        skuList: skuDTOs,
      })
      ElMessage.success('商品更新成功')
    } else {
      await createProduct({
        name: form.name,
        categoryId: form.categoryId || 0,
        mainImage: form.mainImage,
        images: form.images,
        description: form.description,
        price: Number(form.price) || 0,
        status: form.status,
        skuList: skuDTOs,
      })
      ElMessage.success('商品创建成功')
    }
    router.push('/admin/products')
  } catch {
    // error handled by interceptor
  } finally {
    submitting.value = false
  }
}

function handleCancel() {
  router.push('/admin/products')
}

// --- Load product for edit mode ---
async function loadProduct() {
  if (!isEditMode.value || !productId.value) return

  pageLoading.value = true
  try {
    const res = await getProductDetail(productId.value) as any
    const product: ProductDetail = res.data
    if (product) {
      form.name = product.name
      form.categoryId = product.categoryId
      form.mainImage = product.mainImage || ''
      form.images = product.images || []
      form.description = product.description
      form.price = product.price
      form.status = product.status

      if (product.skuList && product.skuList.length > 0) {
        skuList.value = product.skuList.map((s: SkuItem) => ({
          skuName: s.skuName,
          price: s.price,
          stock: s.stock,
        }))
      }
    }
  } catch {
    ElMessage.error('加载商品信息失败')
    router.push('/admin/products')
  } finally {
    pageLoading.value = false
  }
}

onMounted(() => {
  getCategoryList().then((res: any) => {
    categories.value = res.data || []
  }).catch(() => {})
  loadProduct()
})
</script>

<template>
  <div v-loading="pageLoading" class="product-form-page">
    <el-card shadow="hover" class="form-card">
      <template #header>
        <div class="form-card__header">
          <span class="form-card__title">{{ isEditMode ? '编辑商品' : '创建商品' }}</span>
          <el-button text @click="handleCancel">返回列表</el-button>
        </div>
      </template>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="100px"
        style="max-width: 700px"
      >
        <!-- Name -->
        <el-form-item label="商品名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入商品名称" maxlength="100" show-word-limit />
        </el-form-item>

        <!-- Category -->
        <el-form-item label="分类" prop="categoryId">
          <el-select v-model="form.categoryId" placeholder="请选择分类" style="width: 100%">
            <el-option
              v-for="cat in categories"
              :key="cat.id"
              :label="cat.name"
              :value="cat.id"
            />
          </el-select>
        </el-form-item>

        <!-- Price -->
        <el-form-item label="价格" prop="price">
          <el-input-number
            v-model="form.price"
            :min="0"
            :precision="2"
            :step="0.01"
            controls-position="right"
            style="width: 200px"
          />
        </el-form-item>

        <!-- Status -->
        <el-form-item label="状态">
          <el-switch
            v-model="form.status"
            :active-value="1"
            :inactive-value="0"
            active-text="上架"
            inactive-text="下架"
          />
        </el-form-item>

        <!-- Main Image -->
        <el-form-item label="主图">
          <div class="upload-section">
            <div v-if="form.mainImage" class="upload-preview">
              <el-image
                :src="resolveImageUrl(form.mainImage)"
                fit="cover"
                style="width: 120px; height: 120px; border-radius: 4px"
              />
              <el-button
                class="upload-preview__remove"
                type="danger"
                :icon="Delete"
                circle
                size="small"
                @click="form.mainImage = ''"
              />
            </div>
            <el-upload
              v-else
              :show-file-list="false"
              :http-request="handleMainImageUpload"
              accept="image/*"
            >
              <el-button type="primary" :loading="mainImageUploading">上传主图</el-button>
            </el-upload>
          </div>
        </el-form-item>

        <!-- Additional Images -->
        <el-form-item label="商品图片">
          <div class="upload-section">
            <div class="upload-images-grid">
              <div v-for="(img, index) in form.images" :key="index" class="upload-preview">
                <el-image
                  :src="resolveImageUrl(img)"
                  fit="cover"
                  style="width: 120px; height: 120px; border-radius: 4px"
                />
                <el-button
                  class="upload-preview__remove"
                  type="danger"
                  :icon="Delete"
                  circle
                  size="small"
                  @click="removeImage(index)"
                />
              </div>
              <el-upload
                :show-file-list="false"
                :http-request="handleImagesUpload"
                accept="image/*"
              >
                <div class="upload-add-btn">
                  <el-icon :size="24"><Plus /></el-icon>
                  <span>添加图片</span>
                </div>
              </el-upload>
            </div>
          </div>
        </el-form-item>

        <!-- Description -->
        <el-form-item label="商品描述">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="4"
            placeholder="请输入商品描述"
            maxlength="2000"
            show-word-limit
          />
        </el-form-item>

        <!-- SKU List -->
        <el-form-item label="SKU 列表">
          <div class="sku-section">
            <div v-for="(sku, index) in skuList" :key="index" class="sku-row">
              <el-input v-model="sku.skuName" placeholder="规格名称" style="width: 180px" />
              <el-input-number v-model="sku.price" :min="0" :precision="2" :step="0.01" controls-position="right" placeholder="价格" style="width: 140px" />
              <el-input-number v-model="sku.stock" :min="0" :step="1" controls-position="right" placeholder="库存" style="width: 120px" />
              <el-button type="danger" :icon="Delete" circle size="small" :disabled="skuList.length <= 1" @click="removeSkuRow(index)" />
            </div>
            <el-button type="primary" plain :icon="Plus" @click="addSkuRow">添加 SKU</el-button>
          </div>
        </el-form-item>

        <!-- Actions -->
        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="handleSubmit">
            {{ isEditMode ? '更新商品' : '创建商品' }}
          </el-button>
          <el-button @click="handleCancel">取消</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script lang="ts">
import { Delete, Plus } from '@element-plus/icons-vue'
export default {
  components: { Delete, Plus },
}
</script>

<style scoped>
.product-form-page {
  width: 100%;
}

.form-card {
  border-radius: 8px;
}

.form-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.form-card__title {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
}

/* Upload */
.upload-section {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.upload-preview {
  position: relative;
  display: inline-block;
}

.upload-preview__remove {
  position: absolute;
  top: 4px;
  right: 4px;
  opacity: 0.8;
}

.upload-preview__remove:hover {
  opacity: 1;
}

.upload-images-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.upload-add-btn {
  width: 120px;
  height: 120px;
  border: 1px dashed #dcdfe6;
  border-radius: 4px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  color: #909399;
  font-size: 12px;
  cursor: pointer;
  transition: border-color 0.2s;
}

.upload-add-btn:hover {
  border-color: #409eff;
  color: #409eff;
}

/* SKU */
.sku-section {
  width: 100%;
}

.sku-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/admin/ProductFormView.vue
git commit -m "feat(frontend): implement ProductFormView with create/edit modes, image upload, dynamic SKU list, and form validation"
```

---

### Task 5: CategoryManageView (分类管理)

Replace the placeholder `frontend/src/views/admin/CategoryManageView.vue` with a full category management page featuring:
- ElTable showing flat categories: ID, name, icon, sort, status (switch), actions (edit/delete)
- "Add Root Category" button
- ElDialog form for add/edit: parentId (number input), name, icon (URL input), sort
- Inline status toggle via ElSwitch in table

- [ ] **Step 1: Implement CategoryManageView**

Replace `frontend/src/views/admin/CategoryManageView.vue`:

```vue
<script setup lang="ts">
import { ref, onMounted, reactive, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import type { Category } from '@/types/api'
import {
  getCategoryList,
  createCategory,
  updateCategory,
  deleteCategory,
  updateCategoryStatus,
  type CategoryRequest,
} from '@/api/admin/category'
import { formatDateTime } from '@/utils/format'

// --- Table state ---
const categories = ref<Category[]>([])
const loading = ref(false)

// --- Dialog state ---
const dialogVisible = ref(false)
const dialogTitle = computed(() => editingId.value ? '编辑分类' : '添加分类')
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const formSubmitting = ref(false)

const form = reactive<CategoryRequest>({
  parentId: 0,
  name: '',
  icon: '',
  sort: 0,
})

const rules: FormRules = {
  name: [{ required: true, message: '请输入分类名称', trigger: 'blur' }],
}

// --- Build a parent name map for display ---
const parentNameMap = computed(() => {
  const map: Record<number, string> = { 0: '根分类' }
  for (const cat of categories.value) {
    map[cat.id] = cat.name
  }
  return map
})

function getParentName(parentId: number): string {
  return parentNameMap.value[parentId] || `ID:${parentId}`
}

// --- Fetch ---
async function fetchCategories() {
  loading.value = true
  try {
    const res = await getCategoryList() as any
    categories.value = res.data || []
  } catch {
    // error handled by interceptor
  } finally {
    loading.value = false
  }
}

// --- Dialog operations ---
function openAddDialog() {
  editingId.value = null
  form.parentId = 0
  form.name = ''
  form.icon = ''
  form.sort = 0
  dialogVisible.value = true
}

function openEditDialog(row: Category) {
  editingId.value = row.id
  form.parentId = row.parentId
  form.name = row.name
  form.icon = row.icon || ''
  form.sort = row.sort
  dialogVisible.value = true
}

function closeDialog() {
  dialogVisible.value = false
  formRef.value?.resetFields()
}

async function handleSubmit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    ElMessage.warning('请填写必填字段')
    return
  }

  formSubmitting.value = true
  try {
    if (editingId.value) {
      await updateCategory(editingId.value, {
        parentId: form.parentId,
        name: form.name,
        icon: form.icon,
        sort: form.sort,
      })
      ElMessage.success('分类更新成功')
    } else {
      await createCategory({
        parentId: form.parentId,
        name: form.name,
        icon: form.icon,
        sort: form.sort,
      })
      ElMessage.success('分类创建成功')
    }
    closeDialog()
    fetchCategories()
  } catch {
    // error handled by interceptor
  } finally {
    formSubmitting.value = false
  }
}

// --- Status toggle ---
async function handleStatusChange(row: Category) {
  const newStatus = row.status === 1 ? 0 : 1
  try {
    await updateCategoryStatus(row.id, newStatus)
    ElMessage.success(newStatus === 1 ? '已启用' : '已禁用')
    fetchCategories()
  } catch {
    // error handled by interceptor
  }
}

// --- Delete ---
async function handleDelete(row: Category) {
  try {
    await ElMessageBox.confirm(
      `确认删除分类「${row.name}」？删除后不可恢复。`,
      '警告',
      {
        confirmButtonText: '确定删除',
        cancelButtonText: '取消',
        type: 'error',
      }
    )
    await deleteCategory(row.id)
    ElMessage.success('删除成功')
    fetchCategories()
  } catch {
    // cancelled or error
  }
}

onMounted(() => {
  fetchCategories()
})
</script>

<template>
  <div class="category-manage-page">
    <!-- Header -->
    <el-card shadow="hover" class="header-card">
      <div class="header-card__content">
        <span class="header-card__title">分类管理</span>
        <el-button type="primary" @click="openAddDialog">添加根分类</el-button>
      </div>
    </el-card>

    <!-- Category Table -->
    <el-card shadow="hover" class="table-card">
      <el-table
        v-loading="loading"
        :data="categories"
        stripe
        border
        style="width: 100%"
        row-key="id"
        default-expand-all
        :tree-props="{ children: 'children', hasChildren: 'hasChildren' }"
      >
        <el-table-column prop="id" label="ID" width="70" align="center" />
        <el-table-column prop="name" label="分类名称" min-width="160" show-overflow-tooltip />
        <el-table-column label="父分类" width="120">
          <template #default="{ row }">
            {{ getParentName(row.parentId) }}
          </template>
        </el-table-column>
        <el-table-column label="图标" width="100" align="center">
          <template #default="{ row }">
            <el-image
              v-if="row.icon"
              :src="row.icon.startsWith('http') ? row.icon : `http://localhost:9000/ecommerce-images/${row.icon}`"
              fit="cover"
              style="width: 36px; height: 36px; border-radius: 4px"
            />
            <span v-else style="color: #c0c4cc">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="sort" label="排序" width="80" align="center" />
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === 1"
              inline-prompt
              active-text="启用"
              inactive-text="禁用"
              @change="handleStatusChange(row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="170" align="center">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" align="center" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="openEditDialog(row)">编辑</el-button>
            <el-button text type="danger" size="small" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- Add/Edit Dialog -->
    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="480px"
      @closed="closeDialog"
    >
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="80px"
      >
        <el-form-item label="父分类ID" prop="parentId">
          <el-input-number
            v-model="form.parentId"
            :min="0"
            :step="1"
            controls-position="right"
            style="width: 100%"
          />
          <div style="font-size: 12px; color: #909399; margin-top: 4px">
            输入 0 表示根分类
          </div>
        </el-form-item>
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入分类名称" maxlength="50" show-word-limit />
        </el-form-item>
        <el-form-item label="图标" prop="icon">
          <el-input v-model="form.icon" placeholder="图标 URL（可选）" />
        </el-form-item>
        <el-form-item label="排序" prop="sort">
          <el-input-number
            v-model="form.sort"
            :min="0"
            :step="1"
            controls-position="right"
            style="width: 200px"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="closeDialog">取消</el-button>
        <el-button type="primary" :loading="formSubmitting" @click="handleSubmit">
          {{ editingId ? '更新' : '创建' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.category-manage-page {
  width: 100%;
}

.header-card {
  margin-bottom: 16px;
  border-radius: 8px;
}

.header-card__content {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.header-card__title {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
}

.table-card {
  border-radius: 8px;
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/admin/CategoryManageView.vue
git commit -m "feat(frontend): implement CategoryManageView with flat table, status toggle, add/edit dialog, and delete"
```

---

### Task 6: Final Verification

Verify that all Phase 6 files compile without TypeScript errors and the dev server starts cleanly.

- [ ] **Step 1: TypeScript compilation check**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend && npx vue-tsc --noEmit
```

Expected: No errors. Fix any issues found.

- [ ] **Step 2: Dev server smoke test**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend && npm run dev
```

Verify the following routes load without console errors (require backend running on port 8080 for API calls):

1. `http://localhost:5173/admin` -- DashboardView: 4 stat cards + 3 charts render (may show empty data if no backend)
2. `http://localhost:5173/admin/products` -- ProductListView: filter bar + empty table + pagination
3. `http://localhost:5173/admin/products/create` -- ProductFormView: form with all fields + empty SKU row
4. `http://localhost:5173/admin/categories` -- CategoryManageView: table + dialog works

Press `Ctrl+C` to stop the dev server.

- [ ] **Step 3: Final commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add -A frontend/
git commit -m "feat(frontend): complete Phase 6 -- admin dashboard, product management, and category management"
```

---

## Phase 6 Completion Checklist

- [ ] `npm install echarts` -- ECharts 5 installed in package.json
- [ ] `frontend/src/types/api.ts` -- Category interface added
- [ ] `frontend/src/api/admin/dashboard.ts` -- getDashboardOverview, getSalesTrend, getTopProducts, getOrderStatusDistribution, getUserRegistrationTrend
- [ ] `frontend/src/api/admin/product.ts` -- getAdminProductList, createProduct, updateProduct, updateProductStatus, deleteProduct, uploadProductImage
- [ ] `frontend/src/api/admin/category.ts` -- getCategoryList, createCategory, updateCategory, deleteCategory, updateCategoryStatus
- [ ] `frontend/src/views/admin/DashboardView.vue` -- 4 stat cards, sales trend dual-axis line chart, top products table, order status pie chart, user registration trend chart
- [ ] `frontend/src/views/admin/ProductListView.vue` -- filter bar (name/category/status), product table with image/name/price/status/sales/time/actions, pagination
- [ ] `frontend/src/views/admin/ProductFormView.vue` -- create/edit mode detection, form with validation, mainImage upload, multi-image upload, dynamic SKU list, status switch
- [ ] `frontend/src/views/admin/CategoryManageView.vue` -- flat category table, status switch, add/edit dialog (parentId/name/icon/sort), delete confirmation
- [ ] TypeScript compiles without errors (`vue-tsc --noEmit`)
- [ ] All admin routes render without console errors

## Phase 6 Summary

Phase 6 implements the admin dashboard and two core management modules. Key deliverables:

- **ECharts Integration** -- ECharts 5 installed and used for 3 chart types: dual-axis line chart (sales trend with order count + sales amount), donut pie chart (order status distribution), and area line chart (user registration trend). All charts auto-resize on window resize and are properly disposed on component unmount.
- **DashboardView** -- Admin landing page with 4 stat cards (totalUsers/totalOrders/totalSales/todayOrders with colored icons), full-width sales trend chart, and a 3-column bottom row with top products table, order status pie, and user registration trend.
- **Admin API Layer** -- Three new modules under `src/api/admin/`: dashboard.ts (5 overview/trend/ranking APIs), product.ts (5 CRUD APIs + multipart image upload), category.ts (5 CRUD/status APIs). All use the existing Axios request wrapper with automatic JWT token attachment.
- **Product Management** -- Full CRUD flow: ProductListView with search/filter/pagination table, navigation to ProductFormView for create/edit. ProductFormView detects mode from route path, loads existing data in edit mode, supports main image + multi-image upload via custom ElUpload http-request calling the multipart upload endpoint, and has a dynamic SKU list with add/remove rows.
- **Category Management** -- CategoryManageView shows a flat table loaded from `/api/categories/list` with parent name resolution, inline status toggle via ElSwitch, and ElDialog for add/edit with parentId/name/icon/sort fields.
