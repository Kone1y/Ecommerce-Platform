<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getSeckillList, executeSeckill, getSeckillResult } from '@/api/seckill'
import type { SeckillListItem, SeckillResultVO } from '@/api/seckill'
import { getProductDetail } from '@/api/product'
import type { ProductDetail } from '@/types/api'
import { formatPrice } from '@/utils/format'
import { resolveImageUrl, PLACEHOLDER_IMAGE } from '@/utils/image'
import CountdownTimer from '@/components/CountdownTimer.vue'
import { ElMessageBox, ElMessage } from 'element-plus'
import { Picture } from '@element-plus/icons-vue'

const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const seckillList = ref<Array<SeckillListItem & { productName: string; productImage: string | null }>>([])
const seckillPriceMap = ref<Record<number, number>>({})

async function loadSeckillList() {
  loading.value = true
  try {
    const res: any = await getSeckillList()
    const list: SeckillListItem[] = res.data || []

    const enriched = await Promise.all(
      list.map(async (item) => {
        let productName = '商品加载中...'
        let productImage: string | null = null
        try {
          const productRes: any = await getProductDetail(item.productId)
          const product: ProductDetail = productRes.data
          productName = product.name
          productImage = product.mainImage
          seckillPriceMap.value[item.productId] = product.price
        } catch {
        }
        return { ...item, productName, productImage }
      })
    )

    seckillList.value = enriched
  } catch {
  } finally {
    loading.value = false
  }
}

function isButtonEnabled(item: SeckillListItem): boolean {
  if (!userStore.isLoggedIn) return false
  if (item.status !== 1) return false
  if (new Date(item.startTime) > new Date()) return false
  if (new Date(item.endTime) < new Date()) return false
  return true
}

function stockPercent(item: SeckillListItem): number {
  if (item.totalStock === 0) return 0
  return Math.round((item.availableStock / item.totalStock) * 100)
}

function stockColor(item: SeckillListItem): string {
  const pct = stockPercent(item)
  if (pct > 50) return '#67c23a'
  if (pct > 20) return '#e6a23c'
  return '#f56c6c'
}

function buttonText(item: SeckillListItem): string {
  if (!userStore.isLoggedIn) return '请先登录'
  if (new Date(item.endTime) < new Date() || item.status === 2) return '已结束'
  if (new Date(item.startTime) > new Date() || item.status === 0) return '未开始'
  if (item.availableStock <= 0) return '已抢光'
  return '立即抢购'
}

function handleExpired(_id: number) {
  loadSeckillList()
}

async function handleSeckill(item: SeckillListItem) {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录后再参与秒杀')
    router.push('/login')
    return
  }

  if (!isButtonEnabled(item)) return

  try {
    const res: any = await executeSeckill(item.id)
    const message = res.data || '排队中，正在处理订单...'

    ElMessageBox.alert(message, '秒杀提交', {
      confirmButtonText: '查看结果',
      showCancelButton: false,
      closeOnClickModal: false,
      closeOnPressEscape: false,
    })

    pollSeckillResult(item.id)
  } catch {
  }
}

async function pollSeckillResult(seckillProductId: number) {
  const maxAttempts = 60
  let attempts = 0

  const poll = async () => {
    attempts++
    if (attempts > maxAttempts) {
      ElMessage.warning('查询超时，请在订单列表中查看')
      return
    }

    try {
      const res: any = await getSeckillResult(seckillProductId)
      const result: SeckillResultVO | null = res.data

      if (!result) {
        ElMessageBox.close()
        ElMessage.error('秒杀异常，请稍后重试')
        return
      }

      if (result.status === 0) {
        setTimeout(poll, 2000)
        return
      }

      ElMessageBox.close()

      if (result.status === 1 && result.orderId) {
        ElMessageBox.alert(
          '恭喜！秒杀成功，订单已创建。',
          '秒杀成功',
          { confirmButtonText: '查看订单', type: 'success' }
        ).then(() => {
          router.push(`/orders/${result.orderId}`)
        }).catch(() => {})
      } else {
        ElMessageBox.alert(
          result.statusDesc || '秒杀失败，请下次再试',
          '秒杀结果',
          { confirmButtonText: '我知道了', type: 'error' }
        )
      }

      loadSeckillList()
    } catch {
      setTimeout(poll, 2000)
    }
  }

  setTimeout(poll, 2000)
}

function getOriginalPrice(item: SeckillListItem): number {
  return seckillPriceMap.value[item.productId] || item.seckillPrice
}

onMounted(() => {
  loadSeckillList()
})
</script>

<template>
  <div class="seckill-page">
    <div class="seckill-header">
      <h1 class="seckill-title">限时秒杀</h1>
      <p class="seckill-subtitle">超值低价，限量抢购，手慢无！</p>
    </div>

    <div v-loading="loading" class="seckill-list">
      <el-empty v-if="!loading && seckillList.length === 0" description="暂无进行中的秒杀活动" />

      <div v-else class="seckill-grid">
        <div v-for="item in seckillList" :key="item.id" class="seckill-card">
          <div class="card-image">
            <el-image
              :src="resolveImageUrl(item.productImage || '') || PLACEHOLDER_IMAGE"
              fit="cover"
              class="product-img"
            >
              <template #error>
                <div class="image-error">
                  <el-icon :size="40" color="#ccc"><Picture /></el-icon>
                </div>
              </template>
            </el-image>
          </div>

          <div class="card-info">
            <h3 class="product-name" :title="item.productName">{{ item.productName }}</h3>

            <div class="price-row">
              <span class="seckill-price">{{ formatPrice(item.seckillPrice) }}</span>
              <span class="original-price">{{ formatPrice(getOriginalPrice(item)) }}</span>
            </div>

            <div class="stock-row">
              <el-progress
                :percentage="stockPercent(item)"
                :stroke-width="8"
                :color="stockColor(item)"
                :show-text="false"
              />
              <span class="stock-text">
                已抢 {{ item.totalStock - item.availableStock }} / {{ item.totalStock }}
              </span>
            </div>

            <div class="countdown-row">
              <CountdownTimer
                :end-time="item.endTime"
                :start-time="item.startTime"
                :is-active="item.status === 1"
                @expired="handleExpired(item.id)"
              />
            </div>

            <div class="action-row">
              <el-button
                type="danger"
                size="large"
                :disabled="!isButtonEnabled(item)"
                class="seckill-btn"
                @click="handleSeckill(item)"
              >
                {{ buttonText(item) }}
              </el-button>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.seckill-page {
  min-height: 100%;
}

.seckill-header {
  text-align: center;
  padding: 32px 0 24px;
  border-bottom: 2px solid #f5222d;
  margin-bottom: 24px;
}

.seckill-title {
  font-size: 28px;
  font-weight: 700;
  color: #f5222d;
  margin: 0 0 8px;
}

.seckill-subtitle {
  font-size: 14px;
  color: #999;
  margin: 0;
}

.seckill-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 20px;
}

.seckill-card {
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
  transition: transform 0.2s, box-shadow 0.2s;
}

.seckill-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.12);
}

.card-image {
  width: 100%;
  aspect-ratio: 1 / 1;
  overflow: hidden;
  background: #f5f5f5;
}

.product-img {
  width: 100%;
  height: 100%;
}

.image-error {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  background: #f9f9f9;
}

.card-info {
  padding: 16px;
}

.product-name {
  font-size: 14px;
  font-weight: 500;
  color: #333;
  margin: 0 0 8px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.price-row {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 10px;
}

.seckill-price {
  font-size: 22px;
  font-weight: 700;
  color: #f5222d;
}

.original-price {
  font-size: 13px;
  color: #bbb;
  text-decoration: line-through;
}

.stock-row {
  margin-bottom: 10px;
}

.stock-text {
  display: block;
  font-size: 12px;
  color: #999;
  margin-top: 4px;
}

.countdown-row {
  margin-bottom: 12px;
}

.action-row {
  width: 100%;
}

.seckill-btn {
  width: 100%;
  font-size: 15px;
  font-weight: 700;
}
</style>
