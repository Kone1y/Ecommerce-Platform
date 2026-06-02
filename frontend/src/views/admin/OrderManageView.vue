<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance } from 'element-plus'
import { getAdminOrders, getAdminOrderDetail, getAdminOrderItems, shipOrder, refundOrder } from '@/api/admin/order'
import type { Order, OrderItemVO } from '@/types/api'
import { formatPrice, formatDateTime, getOrderStatusText, getOrderStatusColor } from '@/utils/format'

// 搜索表单
const searchFormRef = ref<FormInstance>()
const searchForm = reactive({
  orderNo: '',
  userId: '',
  status: undefined as number | undefined,
})

const statusOptions = [
  { label: '待支付', value: 0 },
  { label: '已支付', value: 1 },
  { label: '待发货', value: 2 },
  { label: '已发货', value: 3 },
  { label: '已完成', value: 4 },
  { label: '已取消', value: 5 },
  { label: '退款中', value: 6 },
  { label: '已退款', value: 7 },
]

// 表格数据
const tableData = ref<Order[]>([])
const loading = ref(false)
const pagination = reactive({
  current: 1,
  size: 10,
  total: 0,
})

// 订单详情弹窗
const detailVisible = ref(false)
const detailData = ref<Order | null>(null)
const detailItems = ref<OrderItemVO[]>([])
const detailLoading = ref(false)

// 加载订单列表
async function fetchOrders() {
  loading.value = true
  try {
    const res: any = await getAdminOrders({
      pageNum: pagination.current,
      pageSize: pagination.size,
      orderNo: searchForm.orderNo || undefined,
      userId: searchForm.userId ? Number(searchForm.userId) : undefined,
      status: searchForm.status ?? undefined,
    })
    const page = res.data
    tableData.value = page.records
    pagination.total = page.total
    pagination.current = page.current
  } finally {
    loading.value = false
  }
}

// 搜索
function handleSearch() {
  pagination.current = 1
  fetchOrders()
}

// 重置搜索
function handleReset() {
  searchForm.orderNo = ''
  searchForm.userId = ''
  searchForm.status = undefined
  handleSearch()
}

// 分页变化
function handlePageChange(page: number) {
  pagination.current = page
  fetchOrders()
}

function handleSizeChange(size: number) {
  pagination.size = size
  pagination.current = 1
  fetchOrders()
}

// 查看订单详情
async function handleViewDetail(row: Order) {
  detailVisible.value = true
  detailLoading.value = true
  detailItems.value = []
  try {
    const [detailRes, itemsRes]: any[] = await Promise.all([
      getAdminOrderDetail(row.id),
      getAdminOrderItems(row.id),
    ])
    detailData.value = detailRes.data
    detailItems.value = itemsRes.data
  } finally {
    detailLoading.value = false
  }
}

// 发货
async function handleShip(row: Order) {
  await ElMessageBox.confirm('确认该订单已发货？', '发货确认', {
    confirmButtonText: '确认发货',
    cancelButtonText: '取消',
    type: 'warning',
  })
  try {
    await shipOrder(row.id)
    ElMessage.success('发货成功')
    fetchOrders()
  } catch {
    // error handled by interceptor
  }
}

// 退款
async function handleRefund(row: Order) {
  await ElMessageBox.confirm('确认对该订单进行退款？退款操作不可撤销。', '退款确认', {
    confirmButtonText: '确认退款',
    cancelButtonText: '取消',
    type: 'warning',
  })
  try {
    await refundOrder(row.id)
    ElMessage.success('退款成功')
    fetchOrders()
  } catch {
    // error handled by interceptor
  }
}

onMounted(() => {
  fetchOrders()
})
</script>

<template>
  <div class="order-manage">
    <el-card shadow="never" class="search-card">
      <el-form ref="searchFormRef" :model="searchForm" inline>
        <el-form-item label="订单编号">
          <el-input
            v-model="searchForm.orderNo"
            placeholder="请输入订单编号"
            clearable
            style="width: 200px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="用户ID">
          <el-input
            v-model="searchForm.userId"
            placeholder="请输入用户ID"
            clearable
            style="width: 140px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="订单状态">
          <el-select
            v-model="searchForm.status"
            placeholder="全部"
            clearable
            style="width: 140px"
          >
            <el-option
              v-for="item in statusOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card shadow="never" style="margin-top: 16px">
      <el-table :data="tableData" v-loading="loading" stripe border style="width: 100%">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="orderNo" label="订单编号" width="220" show-overflow-tooltip />
        <el-table-column prop="userId" label="用户ID" width="100" />
        <el-table-column label="订单金额" width="120" align="right">
          <template #default="{ row }">
            <span style="color: #e6a23c; font-weight: 600">{{ formatPrice(row.totalAmount) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="getOrderStatusColor(row.status) as any" size="small">
              {{ getOrderStatusText(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="支付时间" width="180">
          <template #default="{ row }">
            {{ formatDateTime(row.payTime) }}
          </template>
        </el-table-column>
        <el-table-column label="下单时间" width="180">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleViewDetail(row)">
              详情
            </el-button>
            <el-button
              v-if="row.status === 2"
              type="success"
              link
              size="small"
              @click="handleShip(row)"
            >
              发货
            </el-button>
            <el-button
              v-if="row.status === 1 || row.status === 2"
              type="warning"
              link
              size="small"
              @click="handleRefund(row)"
            >
              退款
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div style="margin-top: 16px; display: flex; justify-content: flex-end">
        <el-pagination
          v-model:current-page="pagination.current"
          v-model:page-size="pagination.size"
          :total="pagination.total"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>

    <!-- 订单详情弹窗 -->
    <el-dialog v-model="detailVisible" title="订单详情" width="700px" destroy-on-close>
      <div v-loading="detailLoading">
        <template v-if="detailData">
          <el-descriptions :column="2" border style="margin-bottom: 20px">
            <el-descriptions-item label="订单编号">{{ detailData.orderNo }}</el-descriptions-item>
            <el-descriptions-item label="用户ID">{{ detailData.userId }}</el-descriptions-item>
            <el-descriptions-item label="订单金额">
              <span style="color: #e6a23c; font-weight: 600">{{ formatPrice(detailData.totalAmount) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="getOrderStatusColor(detailData.status) as any" size="small">
                {{ getOrderStatusText(detailData.status) }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="支付方式">{{ detailData.payMethod || '-' }}</el-descriptions-item>
            <el-descriptions-item label="支付时间">{{ formatDateTime(detailData.payTime) }}</el-descriptions-item>
            <el-descriptions-item label="发货时间">{{ formatDateTime(detailData.shippingTime) }}</el-descriptions-item>
            <el-descriptions-item label="完成时间">{{ formatDateTime(detailData.finishTime) }}</el-descriptions-item>
            <el-descriptions-item label="下单时间">{{ formatDateTime(detailData.createTime) }}</el-descriptions-item>
            <el-descriptions-item label="备注">{{ detailData.remark || '-' }}</el-descriptions-item>
          </el-descriptions>

          <h4 style="margin: 16px 0 12px">商品明细</h4>
          <el-table :data="detailItems" border size="small">
            <el-table-column prop="productName" label="商品名称" show-overflow-tooltip />
            <el-table-column prop="skuName" label="规格" width="120" />
            <el-table-column prop="quantity" label="数量" width="80" align="center" />
            <el-table-column label="单价" width="120" align="right">
              <template #default="{ row }">{{ formatPrice(row.unitPrice) }}</template>
            </el-table-column>
          </el-table>
        </template>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.order-manage {
  padding: 0;
}
.search-card :deep(.el-form-item) {
  margin-bottom: 0;
}
</style>
