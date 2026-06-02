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
