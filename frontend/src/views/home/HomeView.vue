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
