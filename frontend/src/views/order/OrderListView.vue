<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Document, CreditCard, Close, CircleCheck } from '@element-plus/icons-vue'
import { getOrderList, createPayment, cancelOrder, completeOrder } from '@/api/order'
import type { OrderListVO } from '@/types/api'
import { formatPrice, formatDateTime, getOrderStatusText, getOrderStatusColor } from '@/utils/format'

const router = useRouter()

/** Tab definitions */
const tabs = [
  { label: '全部', value: '' },
  { label: '待支付', value: 0 },
  { label: '已支付', value: 1 },
  { label: '待发货', value: 2 },
  { label: '已发货', value: 3 },
  { label: '已完成', value: 4 },
  { label: '已取消', value: 5 },
]

const activeTab = ref('')
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)
const orders = ref<OrderListVO[]>([])
const loading = ref(false)

/** Load orders */
async function loadOrders() {
  loading.value = true
  try {
    const params: any = {
      page: currentPage.value,
      size: pageSize.value,
    }
    if (activeTab.value !== '') {
      params.status = activeTab.value
    }
    const res: any = await getOrderList(params)
    const data = res.data || {}
    orders.value = data.records || []
    total.value = data.total || 0
  } catch {
    ElMessage.error('获取订单列表失败')
  } finally {
    loading.value = false
  }
}

/** Tab change handler */
function handleTabChange(val: string) {
  activeTab.value = val
  currentPage.value = 1
  loadOrders()
}

/** Page change handler */
function handlePageChange(page: number) {
  currentPage.value = page
  loadOrders()
}

/** Go to order detail */
function goDetail(id: number) {
  router.push(`/orders/${id}`)
}

/** Pay order (MOCK) */
async function handlePay(orderId: number) {
  try {
    await createPayment({ orderId, paymentMethod: 'MOCK' })
    ElMessage.success('支付成功')
    loadOrders()
  } catch (err: any) {
    ElMessage.error(err.message || '支付失败')
  }
}

/** Cancel order */
async function handleCancel(orderId: number) {
  try {
    await ElMessageBox.confirm('确定要取消该订单吗？', '提示', { type: 'warning' })
    await cancelOrder(orderId)
    ElMessage.success('订单已取消')
    loadOrders()
  } catch {
    // cancelled or error
  }
}

/** Complete order (confirm receipt) */
async function handleComplete(orderId: number) {
  try {
    await ElMessageBox.confirm('确认已收到商品？', '提示', { type: 'info' })
    await completeOrder(orderId)
    ElMessage.success('已确认收货')
    loadOrders()
  } catch {
    // cancelled or error
  }
}

onMounted(() => {
  loadOrders()
})
</script>

<template>
  <div class="order-list-page">
    <h2 class="page-title">
      <el-icon><Document /></el-icon>
      我的订单
    </h2>

    <!-- Status tabs -->
    <el-tabs v-model="activeTab" class="order-tabs" @tab-change="handleTabChange">
      <el-tab-pane
        v-for="tab in tabs"
        :key="tab.value"
        :label="tab.label"
        :name="tab.value"
      />
    </el-tabs>

    <!-- Order list -->
    <div v-loading="loading" class="order-list">
      <template v-if="orders.length > 0">
        <div
          v-for="order in orders"
          :key="order.id"
          class="order-card"
          @click="goDetail(order.id)"
        >
          <div class="order-header">
            <span class="order-no">订单号：{{ order.orderNo }}</span>
            <span class="order-time">{{ formatDateTime(order.createTime) }}</span>
          </div>
          <div class="order-body">
            <el-tag
              :type="getOrderStatusColor(order.status) as any"
              size="default"
              class="order-status"
            >
              {{ getOrderStatusText(order.status) }}
            </el-tag>
            <div class="order-amount">
              {{ formatPrice(order.totalAmount) }}
            </div>
            <div class="order-actions" @click.stop>
              <!-- 待支付 -->
              <template v-if="order.status === 0">
                <el-button type="primary" size="small" :icon="CreditCard" @click="handlePay(order.id)">
                  去支付
                </el-button>
                <el-button type="danger" size="small" text :icon="Close" @click="handleCancel(order.id)">
                  取消
                </el-button>
              </template>
              <!-- 待发货 -->
              <template v-else-if="order.status === 2">
                <el-button type="danger" size="small" text :icon="Close" @click="handleCancel(order.id)">
                  取消
                </el-button>
              </template>
              <!-- 已发货 -->
              <template v-else-if="order.status === 3">
                <el-button type="primary" size="small" :icon="CircleCheck" @click="handleComplete(order.id)">
                  确认收货
                </el-button>
              </template>
              <!-- 查看详情 always available -->
              <el-button size="small" @click="goDetail(order.id)">
                查看详情
              </el-button>
            </div>
          </div>
        </div>
      </template>

      <!-- Empty -->
      <el-empty v-else-if="!loading" description="暂无订单" />
    </div>

    <!-- Pagination -->
    <div v-if="total > 0" class="pagination-wrapper">
      <el-pagination
        v-model:current-page="currentPage"
        :page-size="pageSize"
        :total="total"
        layout="prev, pager, next"
        background
        @current-change="handlePageChange"
      />
    </div>
  </div>
</template>

<style scoped>
.order-list-page {
  padding: 0;
}

.page-title {
  font-size: 22px;
  font-weight: 600;
  margin-bottom: 20px;
  display: flex;
  align-items: center;
  gap: 8px;
  color: #303133;
}

.order-tabs {
  margin-bottom: 16px;
}

.order-list {
  min-height: 200px;
}

.order-card {
  background: #fff;
  border: 1px solid #ebeef5;
  border-radius: 8px;
  margin-bottom: 12px;
  cursor: pointer;
  transition: box-shadow 0.2s;
}

.order-card:hover {
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
}

.order-header {
  display: flex;
  justify-content: space-between;
  padding: 12px 16px;
  border-bottom: 1px solid #f0f0f0;
  font-size: 13px;
  color: #909399;
}

.order-body {
  display: flex;
  align-items: center;
  padding: 16px;
  gap: 20px;
}

.order-status {
  flex-shrink: 0;
}

.order-amount {
  flex: 1;
  text-align: center;
  font-size: 18px;
  font-weight: 600;
  color: #f56c6c;
}

.order-actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

.pagination-wrapper {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
</style>
