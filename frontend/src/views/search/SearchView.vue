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
