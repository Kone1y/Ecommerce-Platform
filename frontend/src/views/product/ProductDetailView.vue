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
