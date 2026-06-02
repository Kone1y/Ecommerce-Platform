<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft } from '@element-plus/icons-vue'
import { getOrderDetail, createPayment, cancelOrder, completeOrder } from '@/api/order'
import type { OrderDetailVO } from '@/types/api'
import { formatPrice, formatDateTime, getOrderStatusText, getOrderStatusColor } from '@/utils/format'
import { resolveImageUrl, PLACEHOLDER_IMAGE } from '@/utils/image'

const route = useRoute()
const router = useRouter()

const orderId = Number(route.params.id)
const order = ref<OrderDetailVO | null>(null)
const loading = ref(false)

/** Parse address snapshot (may be string or object) */
function parseAddressSnapshot(snapshot: any): { receiverName: string; phone: string; province: string; city: string; district: string; detail: string } | null {
  if (!snapshot) return null
  try {
    const addr = typeof snapshot === 'string' ? JSON.parse(snapshot) : snapshot
    return addr || null
  } catch {
    return null
  }
}

/** Format full address */
function formatAddress(addr: any): string {
  if (!addr) return '-'
  return `${addr.province || ''}${addr.city || ''}${addr.district || ''} ${addr.detail || ''}`.trim()
}

/** Load order detail */
async function loadDetail() {
  loading.value = true
  try {
    const res: any = await getOrderDetail(orderId)
    order.value = res.data
  } catch {
    ElMessage.error('获取订单详情失败')
  } finally {
    loading.value = false
  }
}

/** Go back */
function goBack() {
  router.push('/orders')
}

/** Pay order (MOCK) */
async function handlePay() {
  if (!order.value) return
  try {
    await createPayment({ orderId: order.value.id, paymentMethod: 'MOCK' })
    ElMessage.success('支付成功')
    await loadDetail()
  } catch (err: any) {
    ElMessage.error(err.message || '支付失败')
  }
}

/** Cancel order */
async function handleCancel() {
  if (!order.value) return
  try {
    await ElMessageBox.confirm('确定要取消该订单吗？', '提示', { type: 'warning' })
    await cancelOrder(order.value.id)
    ElMessage.success('订单已取消')
    await loadDetail()
  } catch {
    // cancelled or error
  }
}

/** Complete order */
async function handleComplete() {
  if (!order.value) return
  try {
    await ElMessageBox.confirm('确认已收到商品？', '提示', { type: 'info' })
    await completeOrder(order.value.id)
    ElMessage.success('已确认收货')
    await loadDetail()
  } catch {
    // cancelled or error
  }
}

onMounted(() => {
  loadDetail()
})
</script>

<template>
  <div class="order-detail-page" v-loading="loading">
    <!-- Header -->
    <div class="page-header">
      <el-button text :icon="ArrowLeft" @click="goBack">返回订单列表</el-button>
    </div>

    <template v-if="order">
      <!-- Order info -->
      <div class="section">
        <h3 class="section-title">订单信息</h3>
        <div class="info-grid">
          <div class="info-item">
            <span class="info-label">订单号：</span>
            <span class="info-value">{{ order.orderNo }}</span>
          </div>
          <div class="info-item">
            <span class="info-label">订单状态：</span>
            <el-tag :type="getOrderStatusColor(order.status) as any">
              {{ getOrderStatusText(order.status) }}
            </el-tag>
          </div>
          <div class="info-item">
            <span class="info-label">下单时间：</span>
            <span class="info-value">{{ formatDateTime(order.createTime) }}</span>
          </div>
          <div class="info-item" v-if="order.payTime">
            <span class="info-label">支付时间：</span>
            <span class="info-value">{{ formatDateTime(order.payTime) }}</span>
          </div>
          <div class="info-item" v-if="order.payMethod">
            <span class="info-label">支付方式：</span>
            <span class="info-value">{{ order.payMethod }}</span>
          </div>
          <div class="info-item" v-if="order.shippingTime">
            <span class="info-label">发货时间：</span>
            <span class="info-value">{{ formatDateTime(order.shippingTime) }}</span>
          </div>
          <div class="info-item" v-if="order.finishTime">
            <span class="info-label">完成时间：</span>
            <span class="info-value">{{ formatDateTime(order.finishTime) }}</span>
          </div>
          <div class="info-item">
            <span class="info-label">订单总额：</span>
            <span class="total-price">{{ formatPrice(order.totalAmount) }}</span>
          </div>
        </div>
      </div>

      <!-- Address -->
      <div class="section" v-if="parseAddressSnapshot(order.addressSnapshot)">
        <h3 class="section-title">收货地址</h3>
        <div class="address-info">
          <div class="address-row">
            <strong>{{ parseAddressSnapshot(order.addressSnapshot)?.receiverName }}</strong>
            <span>{{ parseAddressSnapshot(order.addressSnapshot)?.phone }}</span>
          </div>
          <div class="address-text">{{ formatAddress(parseAddressSnapshot(order.addressSnapshot)) }}</div>
        </div>
      </div>

      <!-- Order items -->
      <div class="section">
        <h3 class="section-title">商品明细</h3>
        <el-table :data="order.orderItems" style="width: 100%">
          <el-table-column label="商品" min-width="300">
            <template #default="{ row }">
              <div class="product-cell">
                <el-image
                  :src="resolveImageUrl(row.productImage) || PLACEHOLDER_IMAGE"
                  class="product-image"
                  fit="cover"
                />
                <div class="product-info">
                  <span class="product-name">{{ row.productName }}</span>
                  <span class="sku-name">{{ row.skuName }}</span>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="单价" width="120" align="center">
            <template #default="{ row }">
              {{ formatPrice(row.unitPrice) }}
            </template>
          </el-table-column>
          <el-table-column label="数量" width="80" align="center">
            <template #default="{ row }">
              {{ row.quantity }}
            </template>
          </el-table-column>
          <el-table-column label="小计" width="120" align="center">
            <template #default="{ row }">
              <span class="subtotal">{{ formatPrice(row.totalPrice) }}</span>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- Remark -->
      <div class="section" v-if="order.remark">
        <h3 class="section-title">订单备注</h3>
        <p class="remark-text">{{ order.remark }}</p>
      </div>

      <!-- Actions -->
      <div class="actions-bar">
        <!-- 待支付 -->
        <template v-if="order.status === 0">
          <el-button type="primary" size="large" @click="handlePay">去支付</el-button>
          <el-button type="danger" size="large" plain @click="handleCancel">取消订单</el-button>
        </template>
        <!-- 待发货 -->
        <template v-else-if="order.status === 2">
          <el-button type="danger" size="large" plain @click="handleCancel">取消订单</el-button>
        </template>
        <!-- 已发货 -->
        <template v-else-if="order.status === 3">
          <el-button type="primary" size="large" @click="handleComplete">确认收货</el-button>
        </template>
      </div>
    </template>
  </div>
</template>

<style scoped>
.order-detail-page {
  padding: 0;
}

.page-header {
  margin-bottom: 16px;
}

.section {
  background: #fff;
  border-radius: 8px;
  padding: 20px;
  margin-bottom: 16px;
  border: 1px solid #ebeef5;
}

.section-title {
  font-size: 16px;
  font-weight: 600;
  margin-bottom: 16px;
  color: #303133;
  padding-bottom: 12px;
  border-bottom: 1px solid #f0f0f0;
}

/* Info grid */
.info-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 12px;
}

.info-item {
  display: flex;
  align-items: center;
  gap: 8px;
}

.info-label {
  color: #909399;
  font-size: 14px;
  flex-shrink: 0;
}

.info-value {
  color: #303133;
  font-size: 14px;
}

.total-price {
  color: #f56c6c;
  font-size: 18px;
  font-weight: 700;
}

/* Address */
.address-info {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.address-row {
  display: flex;
  gap: 12px;
  font-size: 14px;
  color: #303133;
}

.address-text {
  font-size: 14px;
  color: #606266;
}

/* Product */
.product-cell {
  display: flex;
  align-items: center;
  gap: 12px;
}

.product-image {
  width: 60px;
  height: 60px;
  border-radius: 6px;
  flex-shrink: 0;
}

.product-info {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.product-name {
  font-size: 14px;
  color: #303133;
}

.sku-name {
  font-size: 12px;
  color: #909399;
}

.subtotal {
  color: #f56c6c;
  font-weight: 600;
}

/* Remark */
.remark-text {
  font-size: 14px;
  color: #606266;
  line-height: 1.6;
}

/* Actions */
.actions-bar {
  display: flex;
  gap: 12px;
  justify-content: flex-end;
  padding: 16px 0;
}
</style>
