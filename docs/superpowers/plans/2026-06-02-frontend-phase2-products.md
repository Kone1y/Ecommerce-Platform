# Frontend Phase 2: Product Browsing + Category Navigation + Search Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement product browsing pages (home, product list, product detail), category tree navigation sidebar, search with suggestions, and seckill entry section on the homepage.

**Architecture:** Three reusable components (ProductCard, CategoryNav, SearchBar) feed into four views (HomeView, ProductListView, ProductDetailView, SearchView). ProductCard is used by HomeView, ProductListView, and SearchView. CategoryNav is used by ProductListView. SearchBar replaces the simple input in DefaultLayout's header. All data is fetched via new API modules (product.ts, search.ts, seckill.ts) that call the Axios request layer from Phase 1.

**Tech Stack:** Vue 3.4 + TypeScript 5 + Element Plus 2.7 + Pinia 2 + Vue Router 4 + Axios 1.7

**Project Root:** `D:\AppCode\langchain\ecommerce-platform`
**Frontend Root:** `D:/AppCode/langchain/ecommerce-platform/frontend`
**Base URL (dev):** `http://localhost:8080`

**Prerequisites:** Phase 1 complete. Frontend compiles and runs at `http://localhost:5173`. Backend running at `http://localhost:8080`.

---

## File Structure

```
ecommerce-platform/
  frontend/
    src/
      api/
        request.ts               (existing — Phase 1)
        auth.ts                  (existing — Phase 1)
        product.ts               (new) — product list, detail, category tree
        search.ts                (new) — search, suggest
        seckill.ts               (new) — seckill list
      components/
        ProductCard.vue          (new) — reusable product card
        CategoryNav.vue          (new) — category tree sidebar
        SearchBar.vue            (new) — search input with suggestions dropdown
      layouts/
        DefaultLayout.vue        (modify) — replace simple search input with SearchBar component
      views/
        home/
          HomeView.vue           (modify) — hero banner, seckill section, recommended products
        product/
          ProductListView.vue    (modify) — full product list with filters and pagination
          ProductDetailView.vue  (modify) — product detail with SKU selector
        search/
          SearchView.vue         (modify) — search results with highlighting
      utils/
        format.ts                (existing — Phase 1)
        image.ts                 (new) — resolve MinIO image URLs
      types/
        api.ts                   (existing — Phase 1)
```

---

### Task 1: API Layer — product.ts, search.ts, seckill.ts

Create API functions that wrap Axios calls for the product browsing, search, and seckill features.

**Backend API details (from controllers):**

| Method | Path | Query Params | Response |
|--------|------|-------------|----------|
| GET | `/api/categories/tree` | — | `Result<List<CategoryTreeItem>>` |
| GET | `/api/products` | `pageNum, pageSize, keyword, categoryId, minPrice, maxPrice, sortField, sortDirection` | `Result<PageResult<Product>>` |
| GET | `/api/products/{id}` | — | `Result<ProductDetail>` |
| GET | `/api/search` | `keyword, page, size, categoryId, minPrice, maxPrice, sort` | `Result<PageResult<SearchResultVO>>` |
| GET | `/api/search/suggest` | `keyword` | `Result<List<SuggestVO>>` |
| GET | `/api/seckill/list` | — | `Result<List<SeckillProduct>>` |

Note: Product list uses `pageNum`/`pageSize` (not `page`/`size`), and `sortField`/`sortDirection` (separate fields, not a single `sort` string).

- [ ] **Step 1: Create image URL utility**

Create `frontend/src/utils/image.ts`:

```typescript
/** MinIO base URL */
const MINIO_BASE = 'http://localhost:9000/ecommerce-images'

/**
 * Resolve image URL.
 * If the URL is already absolute (starts with http), return as-is.
 * Otherwise prepend the MinIO base URL.
 */
export function resolveImageUrl(url: string | null | undefined): string {
  if (!url) return ''
  if (url.startsWith('http://') || url.startsWith('https://')) return url
  return `${MINIO_BASE}/${url}`
}

/** Default placeholder image when product has no image */
export const PLACEHOLDER_IMAGE =
  'https://fuss3.elemecdn.com/e/5d/4a731a90594a4af544c0c25941171jpeg.jpeg'
```

- [ ] **Step 2: Create product API**

Create `frontend/src/api/product.ts`:

```typescript
import request from './request'
import type { Result, PageResult, Product, ProductDetail, CategoryTreeItem } from '@/types/api'

/** Product list query params */
export interface ProductListParams {
  pageNum?: number
  pageSize?: number
  keyword?: string
  categoryId?: number
  minPrice?: number
  maxPrice?: number
  sortField?: string
  sortDirection?: string
}

/** Get category tree */
export function getCategoryTree(): Promise<Result<CategoryTreeItem[]>> {
  return request.get('/api/categories/tree')
}

/** Get product list (paginated) */
export function getProductList(params: ProductListParams): Promise<Result<PageResult<Product>>> {
  return request.get('/api/products', { params })
}

/** Get product detail by ID */
export function getProductDetail(id: number): Promise<Result<ProductDetail>> {
  return request.get(`/api/products/${id}`)
}
```

- [ ] **Step 3: Create search API**

Create `frontend/src/api/search.ts`:

```typescript
import request from './request'
import type { Result, PageResult, SearchResultVO, SuggestVO } from '@/types/api'

/** Search query params */
export interface SearchParams {
  keyword?: string
  page?: number
  size?: number
  categoryId?: number
  minPrice?: number
  maxPrice?: number
  sort?: string
}

/** Search products */
export function searchProducts(params: SearchParams): Promise<Result<PageResult<SearchResultVO>>> {
  return request.get('/api/search', { params })
}

/** Get search suggestions */
export function searchSuggest(keyword: string): Promise<Result<SuggestVO[]>> {
  return request.get('/api/search/suggest', { params: { keyword } })
}
```

- [ ] **Step 4: Create seckill API**

Create `frontend/src/api/seckill.ts`:

```typescript
import request from './request'
import type { Result, SeckillProduct } from '@/types/api'

/** Get active seckill product list */
export function getSeckillList(): Promise<Result<SeckillProduct[]>> {
  return request.get('/api/seckill/list')
}
```

- [ ] **Step 5: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/api/product.ts frontend/src/api/search.ts frontend/src/api/seckill.ts frontend/src/utils/image.ts
git commit -m "feat(frontend): add product, search, seckill API modules and image URL utility"
```

---

### Task 2: ProductCard Component (Reusable)

A card component showing product image, name, price, and sales count. Clicking the card navigates to the product detail page (`/products/:id`).

- [ ] **Step 1: Create ProductCard component**

Create `frontend/src/components/ProductCard.vue`:

```vue
<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { formatPrice } from '@/utils/format'
import { resolveImageUrl, PLACEHOLDER_IMAGE } from '@/utils/image'

const props = defineProps<{
  id: number
  name: string
  mainImage: string | null
  price: number
  saleCount: number
}>()

const router = useRouter()

const imageUrl = computed(() => {
  const resolved = resolveImageUrl(props.mainImage)
  return resolved || PLACEHOLDER_IMAGE
})

function goToDetail() {
  router.push(`/products/${props.id}`)
}
</script>

<template>
  <el-card
    class="product-card"
    :body-style="{ padding: '0' }"
    shadow="hover"
    @click="goToDetail"
  >
    <div class="product-card__image-wrap">
      <el-image
        :src="imageUrl"
        fit="cover"
        class="product-card__image"
        lazy
      >
        <template #error>
          <div class="image-error">
            <el-icon :size="40"><Picture /></el-icon>
          </div>
        </template>
      </el-image>
    </div>
    <div class="product-card__info">
      <p class="product-card__name" :title="name">{{ name }}</p>
      <div class="product-card__bottom">
        <span class="product-card__price">{{ formatPrice(price) }}</span>
        <span class="product-card__sales">已售 {{ saleCount || 0 }}</span>
      </div>
    </div>
  </el-card>
</template>

<style scoped>
.product-card {
  cursor: pointer;
  transition: transform 0.2s;
}

.product-card:hover {
  transform: translateY(-2px);
}

.product-card__image-wrap {
  width: 100%;
  height: 200px;
  overflow: hidden;
  background: #f5f7fa;
}

.product-card__image {
  width: 100%;
  height: 100%;
}

.image-error {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  background: #f5f7fa;
  color: #c0c4cc;
}

.product-card__info {
  padding: 12px;
}

.product-card__name {
  font-size: 14px;
  color: #333;
  line-height: 1.4;
  height: 2.8em;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  margin-bottom: 8px;
}

.product-card__bottom {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
}

.product-card__price {
  font-size: 16px;
  font-weight: 700;
  color: #f56c6c;
}

.product-card__sales {
  font-size: 12px;
  color: #999;
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/components/ProductCard.vue
git commit -m "feat(frontend): add reusable ProductCard component with image, price, and sales display"
```

---

### Task 3: CategoryNav Component

A sidebar navigation showing the category tree loaded from the API. Each category is clickable. Clicking a parent category toggles its children. Clicking a leaf category emits a `select` event with the category ID and navigates or filters the product list.

- [ ] **Step 1: Create CategoryNav component**

Create `frontend/src/components/CategoryNav.vue`:

```vue
<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getCategoryTree } from '@/api/product'
import type { CategoryTreeItem } from '@/types/api'

const emit = defineEmits<{
  select: [categoryId: number, categoryName: string]
}>()

const categories = ref<CategoryTreeItem[]>([])
const expandedKeys = ref<number[]>([])
const loading = ref(false)

async function fetchCategories() {
  loading.value = true
  try {
    const res = await getCategoryTree() as any
    categories.value = res.data || []
  } catch {
    // error handled by interceptor
  } finally {
    loading.value = false
  }
}

function handleNodeClick(data: CategoryTreeItem) {
  // Only emit for leaf nodes (no children) or all nodes — emit always
  emit('select', data.id, data.name)
}

onMounted(() => {
  fetchCategories()
})
</script>

<template>
  <div class="category-nav">
    <div class="category-nav__header">
      <el-icon><Grid /></el-icon>
      <span>商品分类</span>
    </div>
    <el-tree
      v-loading="loading"
      :data="categories"
      :props="{ label: 'name', children: 'children' }"
      node-key="id"
      highlight-current
      default-expand-all
      @node-click="handleNodeClick"
    >
      <template #default="{ data }">
        <span class="category-node">
          <el-icon v-if="data.icon" class="category-node__icon">
            <component :is="data.icon" />
          </el-icon>
          <span class="category-node__label">{{ data.name }}</span>
        </span>
      </template>
    </el-tree>
  </div>
</template>

<style scoped>
.category-nav {
  background: #fff;
  border-radius: 4px;
  padding: 12px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}

.category-nav__header {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 16px;
  font-weight: 600;
  color: #333;
  padding-bottom: 12px;
  border-bottom: 1px solid #ebeef5;
  margin-bottom: 8px;
}

.category-node {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 14px;
}

.category-node__icon {
  font-size: 14px;
  color: #909399;
}

.category-node__label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

:deep(.el-tree-node__content) {
  height: 32px;
}

:deep(.el-tree-node.is-current > .el-tree-node__content) {
  color: #409eff;
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/components/CategoryNav.vue
git commit -m "feat(frontend): add CategoryNav component with tree sidebar and select event"
```

---

### Task 4: SearchBar Component (Replaces DefaultLayout Header Search)

A search input with debounced suggestion dropdown. When the user types, suggestions are fetched from `/api/search/suggest` after a 300ms debounce. Clicking a suggestion navigates to the product detail. Pressing Enter navigates to `/search?keyword=xxx`.

- [ ] **Step 1: Create SearchBar component**

Create `frontend/src/components/SearchBar.vue`:

```vue
<script setup lang="ts">
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { Search } from '@element-plus/icons-vue'
import { searchSuggest } from '@/api/search'
import type { SuggestVO } from '@/types/api'

const router = useRouter()

const keyword = ref('')
const suggestions = ref<SuggestVO[]>([])
const showSuggestions = ref(false)
const loading = ref(false)

let debounceTimer: ReturnType<typeof setTimeout> | null = null

watch(keyword, (val) => {
  // Clear previous timer
  if (debounceTimer) clearTimeout(debounceTimer)

  if (!val.trim()) {
    suggestions.value = []
    showSuggestions.value = false
    return
  }

  // Debounce 300ms
  debounceTimer = setTimeout(async () => {
    loading.value = true
    try {
      const res = await searchSuggest(val.trim()) as any
      suggestions.value = res.data || []
      showSuggestions.value = suggestions.value.length > 0
    } catch {
      suggestions.value = []
    } finally {
      loading.value = false
    }
  }, 300)
})

function handleSearch() {
  showSuggestions.value = false
  if (keyword.value.trim()) {
    router.push({ path: '/search', query: { keyword: keyword.value.trim() } })
  }
}

function handleSelectSuggestion(item: SuggestVO) {
  suggestions.value = []
  showSuggestions.value = false
  keyword.value = ''
  // Navigate to the product detail
  router.push(`/products/${item.productId}`)
}

function handleBlur() {
  // Delay hiding to allow click on suggestion
  setTimeout(() => {
    showSuggestions.value = false
  }, 200)
}

function handleFocus() {
  if (suggestions.value.length > 0) {
    showSuggestions.value = true
  }
}
</script>

<template>
  <div class="search-bar" v-click-outside="() => showSuggestions = false">
    <el-input
      v-model="keyword"
      placeholder="搜索商品..."
      :prefix-icon="Search"
      clearable
      size="large"
      @keyup.enter="handleSearch"
      @focus="handleFocus"
      @blur="handleBlur"
    />
    <div v-if="showSuggestions" class="search-bar__suggestions">
      <div
        v-for="item in suggestions"
        :key="item.productId"
        class="search-bar__suggestion-item"
        @mousedown.prevent="handleSelectSuggestion(item)"
      >
        <el-icon class="search-bar__suggestion-icon"><Search /></el-icon>
        <span>{{ item.text }}</span>
      </div>
    </div>
    <div v-if="showSuggestions && loading" class="search-bar__loading">
      <el-icon class="is-loading"><Loading /></el-icon>
      <span>搜索中...</span>
    </div>
  </div>
</template>

<script lang="ts">
// v-click-outside directive (inline simple version)
import { type Directive } from 'vue'

const ClickOutside: Directive = {
  beforeMount(el, binding) {
    el._clickOutside = (event: MouseEvent) => {
      if (!(el as any).contains(event.target)) {
        binding.value()
      }
    }
    document.addEventListener('mousedown', el._clickOutside as EventListener)
  },
  unmounted(el) {
    document.removeEventListener('mousedown', el._clickOutside as EventListener)
  },
}

export default {
  directives: { ClickOutside },
}
</script>

<style scoped>
.search-bar {
  position: relative;
  flex: 1;
  max-width: 480px;
}

.search-bar__suggestions {
  position: absolute;
  top: 100%;
  left: 0;
  right: 0;
  background: #fff;
  border: 1px solid #e4e7ed;
  border-radius: 4px;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
  z-index: 200;
  max-height: 300px;
  overflow-y: auto;
}

.search-bar__suggestion-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 16px;
  font-size: 14px;
  color: #333;
  cursor: pointer;
  transition: background 0.15s;
}

.search-bar__suggestion-item:hover {
  background: #f5f7fa;
}

.search-bar__suggestion-icon {
  color: #c0c4cc;
  font-size: 14px;
  flex-shrink: 0;
}

.search-bar__loading {
  padding: 10px 16px;
  font-size: 14px;
  color: #999;
  display: flex;
  align-items: center;
  gap: 6px;
}
</style>
```

- [ ] **Step 2: Update DefaultLayout to use SearchBar**

Modify `frontend/src/layouts/DefaultLayout.vue` — replace the inline search input with the SearchBar component.

Replace the search-bar section in the `<script setup>`:

Remove these imports and variables:
```typescript
// REMOVE these:
import { Search } from '@element-plus/icons-vue'
const searchKeyword = ref('')

function handleSearch() {
  if (searchKeyword.value.trim()) {
    router.push({ path: '/search', query: { keyword: searchKeyword.value.trim() } })
  }
}
```

Add the import:
```typescript
// ADD this:
import SearchBar from '@/components/SearchBar.vue'
```

Replace the `<div class="search-bar">` block in the template:

```vue
<!-- BEFORE (remove): -->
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

<!-- AFTER (add): -->
<SearchBar />
```

Also remove the `.search-bar` CSS rule:
```css
/* REMOVE this block: */
.search-bar {
  flex: 1;
  max-width: 480px;
}
```

Full modified `DefaultLayout.vue` (for clarity, showing only changed sections):

**frontend/src/layouts/DefaultLayout.vue (updated):**

```vue
<script setup lang="ts">
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import SearchBar from '@/components/SearchBar.vue'

const router = useRouter()
const userStore = useUserStore()

const isLoggedIn = computed(() => userStore.isLoggedIn)
const isAdmin = computed(() => userStore.isAdmin)
const displayName = computed(() => userStore.username)
const unreadCount = ref(0) // Phase 4 中实现 WebSocket 后更新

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

        <SearchBar />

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

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/components/SearchBar.vue frontend/src/layouts/DefaultLayout.vue
git commit -m "feat(frontend): add SearchBar with debounced suggestions and integrate into DefaultLayout header"
```

---

### Task 5: HomeView (首页)

The homepage contains:
1. A hero banner area (static decorative section).
2. A seckill countdown entry section showing the top 3 active seckill products.
3. A recommended products grid showing the latest 8 products.

- [ ] **Step 1: Implement HomeView**

Replace `frontend/src/views/home/HomeView.vue`:

```vue
<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight } from '@element-plus/icons-vue'
import ProductCard from '@/components/ProductCard.vue'
import { getProductList } from '@/api/product'
import { getSeckillList } from '@/api/seckill'
import { formatPrice } from '@/utils/format'
import { resolveImageUrl, PLACEHOLDER_IMAGE } from '@/utils/image'
import type { Product, SeckillProduct } from '@/types/api'

const router = useRouter()

// Recommended products (latest 8)
const recommendedProducts = ref<Product[]>([])
const loadingProducts = ref(false)

// Seckill products (top 3)
const seckillProducts = ref<SeckillProduct[]>([])
const loadingSeckill = ref(false)

async function fetchRecommendedProducts() {
  loadingProducts.value = true
  try {
    const res = await getProductList({
      pageNum: 1,
      pageSize: 8,
      sortField: 'createTime',
      sortDirection: 'desc',
    }) as any
    recommendedProducts.value = res.data?.records || []
  } catch {
    // error handled by interceptor
  } finally {
    loadingProducts.value = false
  }
}

async function fetchSeckillProducts() {
  loadingSeckill.value = true
  try {
    const res = await getSeckillList() as any
    const all = res.data || []
    seckillProducts.value = all.slice(0, 3)
  } catch {
    // error handled by interceptor
  } finally {
    loadingSeckill.value = false
  }
}

function goSeckill() {
  router.push('/seckill')
}

function formatSeckillTime(time: string): string {
  if (!time) return ''
  const d = new Date(time)
  const pad = (n: number) => n.toString().padStart(2, '0')
  return `${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

onMounted(() => {
  fetchRecommendedProducts()
  fetchSeckillProducts()
})
</script>

<template>
  <div class="home-page">
    <!-- Hero Banner -->
    <section class="hero-banner">
      <div class="hero-banner__content">
        <h1 class="hero-banner__title">B2C 电商平台</h1>
        <p class="hero-banner__subtitle">精选好物，品质生活</p>
        <el-button type="primary" size="large" round @click="router.push('/products')">
          立即选购
        </el-button>
      </div>
    </section>

    <!-- Seckill Section -->
    <section v-if="seckillProducts.length > 0" class="section">
      <div class="section__header">
        <div class="section__title-group">
          <el-icon class="section__icon"><Timer /></el-icon>
          <h2 class="section__title">限时秒杀</h2>
          <el-tag type="danger" effect="dark" size="small">HOT</el-tag>
        </div>
        <el-button text type="primary" @click="goSeckill">
          更多 <el-icon><ArrowRight /></el-icon>
        </el-button>
      </div>
      <div v-loading="loadingSeckill" class="seckill-grid">
        <div
          v-for="item in seckillProducts"
          :key="item.id"
          class="seckill-card"
        >
          <div class="seckill-card__image">
            <el-image
              :src="resolveImageUrl(null) || PLACEHOLDER_IMAGE"
              fit="cover"
              class="seckill-card__img"
            />
          </div>
          <div class="seckill-card__info">
            <span class="seckill-card__price">{{ formatPrice(item.seckillPrice) }}</span>
            <div class="seckill-card__time">
              <el-icon size="12"><Clock /></el-icon>
              <span>{{ formatSeckillTime(item.startTime) }} - {{ formatSeckillTime(item.endTime) }}</span>
            </div>
            <div class="seckill-card__stock">
              <span>库存: {{ item.availableStock }} / {{ item.totalStock }}</span>
            </div>
          </div>
        </div>
      </div>
    </section>

    <!-- Recommended Products Section -->
    <section class="section">
      <div class="section__header">
        <div class="section__title-group">
          <el-icon class="section__icon"><Goods /></el-icon>
          <h2 class="section__title">推荐商品</h2>
        </div>
        <el-button text type="primary" @click="router.push('/products')">
          查看更多 <el-icon><ArrowRight /></el-icon>
        </el-button>
      </div>
      <div v-loading="loadingProducts" class="product-grid">
        <ProductCard
          v-for="product in recommendedProducts"
          :key="product.id"
          :id="product.id"
          :name="product.name"
          :main-image="product.mainImage"
          :price="product.price"
          :sale-count="product.saleCount"
        />
      </div>
      <el-empty
        v-if="!loadingProducts && recommendedProducts.length === 0"
        description="暂无推荐商品"
      />
    </section>
  </div>
</template>

<style scoped>
.home-page {
  width: 100%;
}

/* Hero Banner */
.hero-banner {
  width: 100%;
  min-height: 240px;
  background: linear-gradient(135deg, #409eff 0%, #764ba2 100%);
  border-radius: 8px;
  margin-bottom: 32px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.hero-banner__content {
  text-align: center;
  color: #fff;
}

.hero-banner__title {
  font-size: 36px;
  font-weight: 700;
  margin-bottom: 12px;
}

.hero-banner__subtitle {
  font-size: 18px;
  opacity: 0.9;
  margin-bottom: 24px;
}

/* Section */
.section {
  margin-bottom: 32px;
}

.section__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.section__title-group {
  display: flex;
  align-items: center;
  gap: 8px;
}

.section__icon {
  font-size: 20px;
  color: #409eff;
}

.section__title {
  font-size: 20px;
  font-weight: 600;
  color: #333;
}

/* Seckill Grid */
.seckill-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
}

.seckill-card {
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
  cursor: pointer;
  transition: transform 0.2s;
}

.seckill-card:hover {
  transform: translateY(-2px);
}

.seckill-card__image {
  width: 100%;
  height: 160px;
  background: #f5f7fa;
}

.seckill-card__img {
  width: 100%;
  height: 100%;
}

.seckill-card__info {
  padding: 12px;
}

.seckill-card__price {
  font-size: 20px;
  font-weight: 700;
  color: #f56c6c;
}

.seckill-card__time {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 12px;
  color: #999;
  margin-top: 6px;
}

.seckill-card__stock {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
}

/* Product Grid */
.product-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}

@media (max-width: 1024px) {
  .product-grid {
    grid-template-columns: repeat(3, 1fr);
  }
  .seckill-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

@media (max-width: 768px) {
  .product-grid {
    grid-template-columns: repeat(2, 1fr);
  }
  .seckill-grid {
    grid-template-columns: 1fr;
  }
  .hero-banner {
    min-height: 180px;
  }
  .hero-banner__title {
    font-size: 24px;
  }
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/home/HomeView.vue
git commit -m "feat(frontend): implement HomeView with hero banner, seckill section, and recommended products grid"
```

---

### Task 6: ProductListView (商品列表)

A full product list page with:
- Breadcrumb navigation (Home > Products, optionally showing category name).
- Left sidebar: CategoryNav component for category filtering.
- Top bar: Sort options (default/newest, price asc/desc, sales desc) + price range filter.
- Product grid using ProductCard components.
- Pagination using ElPagination.

- [ ] **Step 1: Implement ProductListView**

Replace `frontend/src/views/product/ProductListView.vue`:

```vue
<script setup lang="ts">
import { ref, computed, onMounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ArrowDown } from '@element-plus/icons-vue'
import CategoryNav from '@/components/CategoryNav.vue'
import ProductCard from '@/components/ProductCard.vue'
import { getProductList } from '@/api/product'
import type { Product } from '@/types/api'

const router = useRouter()
const route = useRoute()

// Category filter
const selectedCategoryId = ref<number | undefined>(undefined)
const selectedCategoryName = ref('')

// Product list state
const products = ref<Product[]>([])
const total = ref(0)
const loading = ref(false)

// Pagination
const currentPage = ref(1)
const pageSize = ref(12)

// Sort
const sortField = ref('createTime')
const sortDirection = ref('desc')

// Price range
const priceRange = ref<[number, number]>([0, 0])

const sortOptions = [
  { label: '综合排序', field: 'createTime', direction: 'desc' },
  { label: '价格从低到高', field: 'price', direction: 'asc' },
  { label: '价格从高到低', field: 'price', direction: 'desc' },
  { label: '销量优先', field: 'saleCount', direction: 'desc' },
]

const currentSortLabel = computed(() => {
  const opt = sortOptions.find(
    (o) => o.field === sortField.value && o.direction === sortDirection.value
  )
  return opt?.label || '综合排序'
})

// Build query params from state
function buildParams() {
  const params: Record<string, any> = {
    pageNum: currentPage.value,
    pageSize: pageSize.value,
    sortField: sortField.value,
    sortDirection: sortDirection.value,
  }
  if (selectedCategoryId.value) {
    params.categoryId = selectedCategoryId.value
  }
  if (priceRange.value[0] > 0) {
    params.minPrice = priceRange.value[0]
  }
  if (priceRange.value[1] > 0) {
    params.maxPrice = priceRange.value[1]
  }
  return params
}

async function fetchProducts() {
  loading.value = true
  try {
    const res = await getProductList(buildParams()) as any
    products.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch {
    // error handled by interceptor
  } finally {
    loading.value = false
  }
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

function handleSortSelect(opt: typeof sortOptions[0]) {
  sortField.value = opt.field
  sortDirection.value = opt.direction
  currentPage.value = 1
  fetchProducts()
}

function handleCategorySelect(categoryId: number, categoryName: string) {
  selectedCategoryId.value = categoryId
  selectedCategoryName.value = categoryName
  currentPage.value = 1
  fetchProducts()
}

function handlePriceFilter() {
  currentPage.value = 1
  fetchProducts()
}

// Initialize from route query
onMounted(() => {
  const categoryId = route.query.categoryId
  if (categoryId && !isNaN(Number(categoryId))) {
    selectedCategoryId.value = Number(categoryId)
  }
  fetchProducts()
})

// Watch route query changes
watch(
  () => route.query.categoryId,
  (val) => {
    if (val && !isNaN(Number(val))) {
      selectedCategoryId.value = Number(val)
    } else {
      selectedCategoryId.value = undefined
      selectedCategoryName.value = ''
    }
    currentPage.value = 1
    fetchProducts()
  }
)
</script>

<template>
  <div class="product-list-page">
    <!-- Breadcrumb -->
    <el-breadcrumb separator="/" class="breadcrumb">
      <el-breadcrumb-item :to="{ path: '/' }">首页</el-breadcrumb-item>
      <el-breadcrumb-item v-if="selectedCategoryName">
        {{ selectedCategoryName }}
      </el-breadcrumb-item>
      <el-breadcrumb-item v-else>商品列表</el-breadcrumb-item>
    </el-breadcrumb>

    <div class="product-list-content">
      <!-- Left Sidebar: CategoryNav -->
      <aside class="product-list-sidebar">
        <CategoryNav @select="handleCategorySelect" />
      </aside>

      <!-- Right: Product List -->
      <div class="product-list-main">
        <!-- Sort & Filter Bar -->
        <div class="filter-bar">
          <div class="filter-bar__sort">
            <span
              v-for="opt in sortOptions"
              :key="opt.label"
              class="filter-bar__sort-item"
              :class="{
                active:
                  sortField === opt.field && sortDirection === opt.direction,
              }"
              @click="handleSortSelect(opt)"
            >
              {{ opt.label }}
              <el-icon
                v-if="
                  sortField === opt.field &&
                  sortDirection === opt.direction &&
                  opt.field === 'price'
                "
                :size="12"
              >
                <ArrowDown />
              </el-icon>
            </span>
          </div>
          <div class="filter-bar__price">
            <el-input-number
              v-model="priceRange[0]"
              :min="0"
              :max="priceRange[1] || 999999"
              :controls="false"
              placeholder="最低价"
              size="small"
              class="filter-bar__price-input"
            />
            <span class="filter-bar__price-sep">-</span>
            <el-input-number
              v-model="priceRange[1]"
              :min="priceRange[0] || 0"
              :max="999999"
              :controls="false"
              placeholder="最高价"
              size="small"
              class="filter-bar__price-input"
            />
            <el-button size="small" type="primary" @click="handlePriceFilter">
              确定
            </el-button>
          </div>
        </div>

        <!-- Product Grid -->
        <div v-loading="loading" class="product-grid">
          <ProductCard
            v-for="product in products"
            :key="product.id"
            :id="product.id"
            :name="product.name"
            :main-image="product.mainImage"
            :price="product.price"
            :sale-count="product.saleCount"
          />
        </div>

        <!-- Empty State -->
        <el-empty
          v-if="!loading && products.length === 0"
          description="暂无符合条件的商品"
        />

        <!-- Pagination -->
        <div v-if="total > 0" class="pagination-wrap">
          <el-pagination
            v-model:current-page="currentPage"
            v-model:page-size="pageSize"
            :page-sizes="[12, 24, 36]"
            :total="total"
            layout="total, sizes, prev, pager, next, jumper"
            @current-change="handlePageChange"
            @size-change="handleSizeChange"
          />
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.product-list-page {
  width: 100%;
}

.breadcrumb {
  margin-bottom: 16px;
}

.product-list-content {
  display: flex;
  gap: 20px;
}

.product-list-sidebar {
  width: 220px;
  flex-shrink: 0;
}

.product-list-main {
  flex: 1;
  min-width: 0;
}

/* Filter Bar */
.filter-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  padding: 12px 16px;
  border-radius: 4px;
  margin-bottom: 16px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
  flex-wrap: wrap;
  gap: 8px;
}

.filter-bar__sort {
  display: flex;
  align-items: center;
  gap: 4px;
}

.filter-bar__sort-item {
  padding: 6px 14px;
  font-size: 14px;
  color: #666;
  cursor: pointer;
  border: 1px solid transparent;
  border-radius: 4px;
  transition: all 0.2s;
  display: flex;
  align-items: center;
  gap: 2px;
}

.filter-bar__sort-item:hover {
  color: #409eff;
  background: #ecf5ff;
}

.filter-bar__sort-item.active {
  color: #409eff;
  border-color: #409eff;
  background: #ecf5ff;
}

.filter-bar__price {
  display: flex;
  align-items: center;
  gap: 4px;
}

.filter-bar__price-input {
  width: 100px;
}

.filter-bar__price-sep {
  color: #999;
}

/* Product Grid */
.product-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16px;
}

@media (max-width: 1024px) {
  .product-grid {
    grid-template-columns: repeat(2, 1fr);
  }
  .product-list-sidebar {
    width: 180px;
  }
}

@media (max-width: 768px) {
  .product-list-content {
    flex-direction: column;
  }
  .product-list-sidebar {
    width: 100%;
  }
  .product-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

/* Pagination */
.pagination-wrap {
  display: flex;
  justify-content: center;
  margin-top: 24px;
  padding: 16px 0;
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/product/ProductListView.vue
git commit -m "feat(frontend): implement ProductListView with category filter, sort, price range, and pagination"
```

---

### Task 7: ProductDetailView (商品详情)

A product detail page with:
- Image gallery: main image with thumbnails below. Clicking a thumbnail changes the main image.
- Product name, price, sales count.
- SKU selector: display each SKU attribute key as a group (e.g., "Color", "Size") with clickable value buttons. The selected combination determines the active SKU.
- Stock display for the selected SKU.
- "Add to Cart" button (disabled when stock is 0, or when not logged in; full cart logic in Phase 3).
- Product description in a tab.

The SKU selector logic:
1. Extract all unique attribute keys from all SKU items (e.g., `["color", "size"]`).
2. For each key, collect all unique values across all SKUs.
3. Display each key group as a label + buttons.
4. The user clicks one value per key.
5. Find the matching SKU by comparing selected attributes. If no exact match, show "unavailable".
6. Display the matched SKU's price and stock.

- [ ] **Step 1: Implement ProductDetailView**

Replace `frontend/src/views/product/ProductDetailView.vue`:

```vue
<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'
import { getProductDetail } from '@/api/product'
import { formatPrice } from '@/utils/format'
import { resolveImageUrl, PLACEHOLDER_IMAGE } from '@/utils/image'
import type { ProductDetail, SkuItem } from '@/types/api'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const product = ref<ProductDetail | null>(null)
const loading = ref(false)
const currentImageIndex = ref(0)

// SKU selection state: { "color": "red", "size": "XL" }
const selectedAttrs = ref<Record<string, string>>({})

// Get all images (mainImage + images array)
const allImages = computed(() => {
  if (!product.value) return []
  const images: string[] = []
  if (product.value.mainImage) {
    images.push(product.value.mainImage)
  }
  if (product.value.images && product.value.images.length > 0) {
    for (const img of product.value.images) {
      if (img !== product.value.mainImage) {
        images.push(img)
      }
    }
  }
  return images
})

const mainImageUrl = computed(() => {
  const images = allImages.value
  if (images.length === 0) return PLACEHOLDER_IMAGE
  return resolveImageUrl(images[currentImageIndex.value])
})

// Extract unique attribute keys and their possible values
const skuAttributeGroups = computed(() => {
  if (!product.value?.skuList || product.value.skuList.length === 0) return []
  const keyOrder: string[] = []
  const valueMap = new Map<string, Set<string>>()

  for (const sku of product.value.skuList) {
    const attrs = (sku.attributes as Record<string, string>) || {}
    for (const [key, value] of Object.entries(attrs)) {
      if (!keyOrder.includes(key)) {
        keyOrder.push(key)
      }
      if (!valueMap.has(key)) {
        valueMap.set(key, new Set())
      }
      valueMap.get(key)!.add(value)
    }
  }

  return keyOrder.map((key) => ({
    key,
    values: Array.from(valueMap.get(key)!).sort(),
  }))
})

// Find the SKU matching current selection
const matchedSku = computed<SkuItem | null>(() => {
  if (!product.value?.skuList) return null
  const selection = selectedAttrs.value
  const keys = Object.keys(selection)
  if (keys.length === 0) return product.value.skuList[0] || null

  return (
    product.value.skuList.find((sku) => {
      const attrs = (sku.attributes as Record<string, string>) || {}
      return keys.every((k) => attrs[k] === selection[k])
    }) || null
  )
})

const currentPrice = computed(() => {
  return matchedSku.value?.price ?? product.value?.price ?? 0
})

const currentStock = computed(() => {
  return matchedSku.value?.stock ?? 0
})

const canAddToCart = computed(() => {
  return userStore.isLoggedIn && currentStock.value > 0 && matchedSku.value !== null
})

function selectAttribute(key: string, value: string) {
  selectedAttrs.value = { ...selectedAttrs.value, [key]: value }
}

function setMainImage(index: number) {
  currentImageIndex.value = index
}

function handleAddToCart() {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录')
    router.push({ path: '/login', query: { redirect: route.fullPath } })
    return
  }
  if (!matchedSku.value) {
    ElMessage.warning('请选择商品规格')
    return
  }
  if (currentStock.value <= 0) {
    ElMessage.warning('该规格已售罄')
    return
  }
  // Cart API will be implemented in Phase 3
  ElMessage.info('购物车功能将在 Phase 3 中实现')
}

function goProductList() {
  router.push('/products')
}

async function fetchProductDetail() {
  const id = Number(route.params.id)
  if (isNaN(id)) return

  loading.value = true
  try {
    const res = await getProductDetail(id) as any
    product.value = res.data || null
    // Initialize selected attrs with first SKU's attributes
    if (product.value?.skuList?.length) {
      const firstAttrs = (product.value.skuList[0].attributes as Record<string, string>) || {}
      selectedAttrs.value = { ...firstAttrs }
    }
  } catch {
    // error handled by interceptor
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  fetchProductDetail()
})
</script>

<template>
  <div v-loading="loading" class="product-detail-page">
    <el-breadcrumb separator="/" class="breadcrumb">
      <el-breadcrumb-item :to="{ path: '/' }">首页</el-breadcrumb-item>
      <el-breadcrumb-item @click="goProductList">{{ product?.categoryName || '商品列表' }}</el-breadcrumb-item>
      <el-breadcrumb-item>{{ product?.name || '商品详情' }}</el-breadcrumb-item>
    </el-breadcrumb>

    <div v-if="product" class="detail-content">
      <!-- Left: Image Gallery -->
      <div class="detail-gallery">
        <div class="detail-gallery__main">
          <el-image :src="mainImageUrl" fit="contain" class="detail-gallery__main-img">
            <template #error>
              <div class="image-error">
                <el-icon :size="60"><Picture /></el-icon>
              </div>
            </template>
          </el-image>
        </div>
        <div class="detail-gallery__thumbs">
          <div
            v-for="(img, index) in allImages"
            :key="index"
            class="detail-gallery__thumb"
            :class="{ active: index === currentImageIndex }"
            @click="setMainImage(index)"
          >
            <el-image :src="resolveImageUrl(img)" fit="cover" />
          </div>
        </div>
      </div>

      <!-- Right: Product Info -->
      <div class="detail-info">
        <h1 class="detail-info__name">{{ product.name }}</h1>

        <div class="detail-info__price-row">
          <span class="detail-info__price-label">价格</span>
          <span class="detail-info__price">{{ formatPrice(currentPrice) }}</span>
          <span class="detail-info__sales">累计销量 {{ product.saleCount || 0 }}</span>
        </div>

        <!-- SKU Selector -->
        <div v-if="skuAttributeGroups.length > 0" class="detail-info__sku-section">
          <div
            v-for="group in skuAttributeGroups"
            :key="group.key"
            class="detail-info__sku-group"
          >
            <span class="detail-info__sku-label">{{ group.key }}:</span>
            <div class="detail-info__sku-options">
              <el-button
                v-for="val in group.values"
                :key="val"
                size="small"
                :type="selectedAttrs[group.key] === val ? 'primary' : 'default'"
                @click="selectAttribute(group.key, val)"
              >
                {{ val }}
              </el-button>
            </div>
          </div>
        </div>

        <!-- Stock -->
        <div class="detail-info__stock-row">
          <span class="detail-info__stock-label">库存:</span>
          <span :class="['detail-info__stock', { 'out-of-stock': currentStock <= 0 }]">
            {{ currentStock > 0 ? `${currentStock} 件` : '已售罄' }}
          </span>
        </div>

        <!-- Selected SKU name -->
        <div v-if="matchedSku?.skuName" class="detail-info__sku-name">
          已选: {{ matchedSku.skuName }}
        </div>

        <!-- Action Buttons -->
        <div class="detail-info__actions">
          <el-button
            type="primary"
            size="large"
            :disabled="!canAddToCart"
            @click="handleAddToCart"
          >
            加入购物车
          </el-button>
          <el-button
            size="large"
            :disabled="currentStock <= 0"
          >
            立即购买
          </el-button>
        </div>
      </div>
    </div>

    <el-empty v-if="!loading && !product" description="商品不存在" />

    <!-- Description Tab -->
    <div v-if="product" class="detail-tabs">
      <el-tabs>
        <el-tab-pane label="商品详情">
          <div class="detail-description" v-html="product.description || '<p>暂无商品描述</p>'">
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<style scoped>
.product-detail-page {
  width: 100%;
}

.breadcrumb {
  margin-bottom: 16px;
}

.detail-content {
  display: flex;
  gap: 32px;
  background: #fff;
  padding: 24px;
  border-radius: 8px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
  margin-bottom: 24px;
}

/* Gallery */
.detail-gallery {
  width: 420px;
  flex-shrink: 0;
}

.detail-gallery__main {
  width: 100%;
  height: 420px;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  overflow: hidden;
  background: #f5f7fa;
  margin-bottom: 12px;
}

.detail-gallery__main-img {
  width: 100%;
  height: 100%;
}

.image-error {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  background: #f5f7fa;
  color: #c0c4cc;
}

.detail-gallery__thumbs {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.detail-gallery__thumb {
  width: 72px;
  height: 72px;
  border: 2px solid transparent;
  border-radius: 4px;
  overflow: hidden;
  cursor: pointer;
  transition: border-color 0.2s;
}

.detail-gallery__thumb:hover,
.detail-gallery__thumb.active {
  border-color: #409eff;
}

.detail-gallery__thumb .el-image {
  width: 100%;
  height: 100%;
}

/* Info */
.detail-info {
  flex: 1;
  min-width: 0;
}

.detail-info__name {
  font-size: 22px;
  font-weight: 600;
  color: #333;
  margin-bottom: 16px;
  line-height: 1.4;
}

.detail-info__price-row {
  display: flex;
  align-items: baseline;
  gap: 16px;
  background: #fdf6ec;
  padding: 16px;
  border-radius: 4px;
  margin-bottom: 20px;
}

.detail-info__price-label {
  font-size: 14px;
  color: #999;
}

.detail-info__price {
  font-size: 28px;
  font-weight: 700;
  color: #f56c6c;
}

.detail-info__sales {
  font-size: 14px;
  color: #999;
}

/* SKU Section */
.detail-info__sku-section {
  margin-bottom: 16px;
}

.detail-info__sku-group {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-bottom: 12px;
}

.detail-info__sku-label {
  font-size: 14px;
  color: #666;
  min-width: 60px;
  line-height: 32px;
  flex-shrink: 0;
}

.detail-info__sku-options {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

/* Stock */
.detail-info__stock-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}

.detail-info__stock-label {
  font-size: 14px;
  color: #666;
}

.detail-info__stock {
  font-size: 14px;
  color: #67c23a;
}

.detail-info__stock.out-of-stock {
  color: #f56c6c;
}

.detail-info__sku-name {
  font-size: 13px;
  color: #909399;
  margin-bottom: 20px;
}

/* Actions */
.detail-info__actions {
  display: flex;
  gap: 12px;
  padding-top: 16px;
  border-top: 1px solid #ebeef5;
}

.detail-info__actions .el-button {
  min-width: 140px;
}

/* Tabs */
.detail-tabs {
  background: #fff;
  padding: 16px 24px;
  border-radius: 8px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}

.detail-description {
  padding: 16px 0;
  line-height: 1.8;
  color: #333;
  font-size: 14px;
}

.detail-description :deep(img) {
  max-width: 100%;
  height: auto;
}

@media (max-width: 768px) {
  .detail-content {
    flex-direction: column;
  }
  .detail-gallery {
    width: 100%;
  }
  .detail-gallery__main {
    height: 300px;
  }
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/product/ProductDetailView.vue
git commit -m "feat(frontend): implement ProductDetailView with image gallery, SKU selector, and description tab"
```

---

### Task 8: SearchView (搜索结果)

A search results page with:
- Search input at the top (pre-filled from route query `keyword`).
- Search results grid using ProductCard-like cards (but with `highlightName` for highlighted text).
- Pagination.
- Empty state when no keyword or no results.

- [ ] **Step 1: Implement SearchView**

Replace `frontend/src/views/search/SearchView.vue`:

```vue
<script setup lang="ts">
import { ref, computed, onMounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { Search } from '@element-plus/icons-vue'
import { formatPrice } from '@/utils/format'
import { resolveImageUrl, PLACEHOLDER_IMAGE } from '@/utils/image'
import { searchProducts } from '@/api/search'
import type { SearchResultVO } from '@/types/api'

const router = useRouter()
const route = useRoute()

// Search state
const searchKeyword = ref('')
const results = ref<SearchResultVO[]>([])
const total = ref(0)
const loading = ref(false)

// Pagination
const currentPage = ref(1)
const pageSize = ref(20)

const hasKeyword = computed(() => !!searchKeyword.value.trim())

async function doSearch() {
  const keyword = searchKeyword.value.trim()
  if (!keyword) {
    results.value = []
    total.value = 0
    return
  }

  loading.value = true
  try {
    const res = await searchProducts({
      keyword,
      page: currentPage.value,
      size: pageSize.value,
    }) as any
    results.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch {
    // error handled by interceptor
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  const keyword = searchKeyword.value.trim()
  if (keyword) {
    router.replace({ path: '/search', query: { keyword } })
  }
}

function handlePageChange(page: number) {
  currentPage.value = page
  doSearch()
}

function handleSizeChange(size: number) {
  pageSize.value = size
  currentPage.value = 1
  doSearch()
}

function goToDetail(item: SearchResultVO) {
  router.push(`/products/${item.id}`)
}

function highlightName(item: SearchResultVO): string {
  return item.highlightName || item.name
}

// Initialize from route query
onMounted(() => {
  const kw = route.query.keyword as string | undefined
  if (kw) {
    searchKeyword.value = kw
    doSearch()
  }
})

// Watch route query changes
watch(
  () => route.query.keyword,
  (val) => {
    const kw = val as string | undefined
    searchKeyword.value = kw || ''
    currentPage.value = 1
    if (kw) {
      doSearch()
    } else {
      results.value = []
      total.value = 0
    }
  }
)
</script>

<template>
  <div class="search-page">
    <el-breadcrumb separator="/" class="breadcrumb">
      <el-breadcrumb-item :to="{ path: '/' }">首页</el-breadcrumb-item>
      <el-breadcrumb-item>搜索结果</el-breadcrumb-item>
    </el-breadcrumb>

    <!-- Search Input -->
    <div class="search-input-wrap">
      <el-input
        v-model="searchKeyword"
        placeholder="输入关键词搜索商品..."
        :prefix-icon="Search"
        clearable
        size="large"
        @keyup.enter="handleSearch"
      />
      <el-button type="primary" size="large" @click="handleSearch">搜索</el-button>
    </div>

    <!-- Results Header -->
    <div v-if="hasKeyword" class="results-header">
      <span>搜索 "<strong>{{ searchKeyword.trim() }}</strong>" 共找到 <strong>{{ total }}</strong> 件商品</span>
    </div>

    <!-- Results Grid -->
    <div v-if="hasKeyword" v-loading="loading" class="results-grid">
      <div
        v-for="item in results"
        :key="item.id"
        class="search-card"
        @click="goToDetail(item)"
      >
        <div class="search-card__image-wrap">
          <el-image
            :src="resolveImageUrl(item.mainImage) || PLACEHOLDER_IMAGE"
            fit="cover"
            class="search-card__image"
            lazy
          >
            <template #error>
              <div class="image-error">
                <el-icon :size="30"><Picture /></el-icon>
              </div>
            </template>
          </el-image>
        </div>
        <div class="search-card__info">
          <p class="search-card__name" :title="item.name">
            <!-- Use v-html for highlighted name -->
            <span v-html="highlightName(item)" />
          </p>
          <div class="search-card__meta">
            <el-tag size="small" type="info">{{ item.categoryName }}</el-tag>
          </div>
          <div class="search-card__bottom">
            <span class="search-card__price">{{ formatPrice(item.price) }}</span>
            <span class="search-card__sales">已售 {{ item.saleCount || 0 }}</span>
          </div>
        </div>
      </div>
    </div>

    <!-- Empty States -->
    <div v-if="!hasKeyword" class="empty-state">
      <el-empty description="请输入关键词搜索商品">
        <template #image>
          <el-icon :size="80" color="#c0c4cc"><Search /></el-icon>
        </template>
      </el-empty>
    </div>

    <el-empty
      v-if="hasKeyword && !loading && results.length === 0"
      description="未找到相关商品，试试其他关键词"
    />

    <!-- Pagination -->
    <div v-if="total > 0" class="pagination-wrap">
      <el-pagination
        v-model:current-page="currentPage"
        v-model:page-size="pageSize"
        :page-sizes="[20, 40, 60]"
        :total="total"
        layout="total, sizes, prev, pager, next, jumper"
        @current-change="handlePageChange"
        @size-change="handleSizeChange"
      />
    </div>
  </div>
</template>

<style scoped>
.search-page {
  width: 100%;
}

.breadcrumb {
  margin-bottom: 16px;
}

/* Search Input */
.search-input-wrap {
  display: flex;
  gap: 12px;
  margin-bottom: 20px;
}

.search-input-wrap .el-input {
  flex: 1;
}

/* Results Header */
.results-header {
  font-size: 14px;
  color: #666;
  margin-bottom: 16px;
  padding-bottom: 12px;
  border-bottom: 1px solid #ebeef5;
}

/* Results Grid */
.results-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}

@media (max-width: 1024px) {
  .results-grid {
    grid-template-columns: repeat(3, 1fr);
  }
}

@media (max-width: 768px) {
  .results-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}

/* Search Card */
.search-card {
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
  cursor: pointer;
  transition: transform 0.2s;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}

.search-card:hover {
  transform: translateY(-2px);
}

.search-card__image-wrap {
  width: 100%;
  height: 180px;
  background: #f5f7fa;
}

.search-card__image {
  width: 100%;
  height: 100%;
}

.image-error {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  background: #f5f7fa;
  color: #c0c4cc;
}

.search-card__info {
  padding: 12px;
}

.search-card__name {
  font-size: 14px;
  color: #333;
  line-height: 1.4;
  height: 2.8em;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  margin-bottom: 8px;
}

.search-card__name :deep(em) {
  font-style: normal;
  color: #f56c6c;
  font-weight: 600;
}

.search-card__meta {
  margin-bottom: 6px;
}

.search-card__bottom {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
}

.search-card__price {
  font-size: 16px;
  font-weight: 700;
  color: #f56c6c;
}

.search-card__sales {
  font-size: 12px;
  color: #999;
}

/* Empty */
.empty-state {
  padding: 60px 0;
}

/* Pagination */
.pagination-wrap {
  display: flex;
  justify-content: center;
  margin-top: 24px;
  padding: 16px 0;
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/search/SearchView.vue
git commit -m "feat(frontend): implement SearchView with keyword search, highlighted results, and pagination"
```

---

### Task 9: Final Verification and Cleanup

Verify that all Phase 2 components compile, the dev server starts, and all pages are accessible.

- [ ] **Step 1: Verify TypeScript compilation**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend
npx vue-tsc --noEmit
```

Expected: No errors.

Fix any errors if found.

- [ ] **Step 2: Start dev server and manually verify**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend
npm run dev
```

Verify the following pages (note: requires backend running for full functionality):

1. `http://localhost:5173/` — HomeView: hero banner, seckill section (if active seckill products exist), recommended products grid.
2. `http://localhost:5173/products` — ProductListView: category sidebar on left, sort/filter bar, product grid, pagination.
3. `http://localhost:5173/products/1` — ProductDetailView: image gallery, product info, SKU selector, description tab.
4. `http://localhost:5173/search?keyword=test` — SearchView: search input, results grid with highlighting, pagination.
5. DefaultLayout header — SearchBar component shows with debounced suggestions (if Elasticsearch is running).

Press `Ctrl+C` to stop the dev server.

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add -A frontend/
git commit -m "feat(frontend): complete Phase 2 - product browsing, category navigation, and search"
```

---

## Phase 2 Completion Checklist

- [ ] `frontend/src/api/product.ts` — getCategoryTree, getProductList, getProductDetail
- [ ] `frontend/src/api/search.ts` — searchProducts, searchSuggest
- [ ] `frontend/src/api/seckill.ts` — getSeckillList
- [ ] `frontend/src/utils/image.ts` — resolveImageUrl, PLACEHOLDER_IMAGE
- [ ] `frontend/src/components/ProductCard.vue` — reusable product card with image, name, price, sales
- [ ] `frontend/src/components/CategoryNav.vue` — category tree sidebar with select event
- [ ] `frontend/src/components/SearchBar.vue` — debounced search with suggestions dropdown
- [ ] `frontend/src/layouts/DefaultLayout.vue` — updated to use SearchBar component
- [ ] `frontend/src/views/home/HomeView.vue` — hero banner, seckill section, recommended products grid
- [ ] `frontend/src/views/product/ProductListView.vue` — breadcrumb, category sidebar, sort/filter, product grid, pagination
- [ ] `frontend/src/views/product/ProductDetailView.vue` — image gallery, SKU selector, stock, add-to-cart, description tab
- [ ] `frontend/src/views/search/SearchView.vue` — search input, results with highlighting, pagination
- [ ] TypeScript compiles without errors
- [ ] All pages render without 404 errors
- [ ] SearchBar integrates into DefaultLayout header correctly

## Phase 2 Summary

Phase 2 implements the core product browsing experience. Key deliverables:

- **API Layer** — Three new modules (product.ts, search.ts, seckill.ts) with typed request functions for all public product/search/seckill endpoints. Image URL utility resolves MinIO paths.
- **ProductCard** — Reusable card component used across HomeView, ProductListView, and SearchView for consistent product display.
- **CategoryNav** — Tree-based sidebar navigation loaded from `/api/categories/tree`, emits `select` events for filtering.
- **SearchBar** — Debounced (300ms) search input with suggestion dropdown from `/api/search/suggest`, replaces the simple header input in DefaultLayout.
- **HomeView** — Landing page with hero banner, top 3 active seckill products (from `/api/seckill/list`), and 8 latest recommended products.
- **ProductListView** — Full-featured product browsing: category sidebar filter, sort options (newest, price asc/desc, sales), price range filter, paginated product grid.
- **ProductDetailView** — Complete product detail: image gallery with thumbnails, SKU attribute selector (dynamic from SKU attributes map), price/stock display, add-to-cart placeholder, description tab.
- **SearchView** — Search results with highlighted keyword matches, category tags, paginated grid, empty states for no keyword and no results.
