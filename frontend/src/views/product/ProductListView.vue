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
