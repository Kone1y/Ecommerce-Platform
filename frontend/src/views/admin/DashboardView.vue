<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, nextTick } from 'vue'
import * as echarts from 'echarts'
import { User, ShoppingCart, Money, Timer } from '@element-plus/icons-vue'
import {
  getDashboardOverview,
  getSalesTrend,
  getTopProducts,
  getOrderStatusDistribution,
  getUserRegistrationTrend,
} from '@/api/admin/dashboard'
import type {
  DashboardOverviewVO,
  SalesTrendVO,
  TopProductVO,
  OrderStatusVO,
  UserRegistrationTrendVO,
} from '@/types/api'
import { formatPrice } from '@/utils/format'

const overview = ref<DashboardOverviewVO>({
  totalUsers: 0,
  totalOrders: 0,
  totalSales: 0,
  todayOrders: 0,
  todaySales: 0,
})
const overviewLoading = ref(false)

const salesTrendData = ref<SalesTrendVO[]>([])
const salesChartRef = ref<HTMLDivElement | null>(null)
let salesChart: echarts.ECharts | null = null

const topProducts = ref<TopProductVO[]>([])
const topProductsLoading = ref(false)

const orderStatusData = ref<OrderStatusVO[]>([])
const orderStatusChartRef = ref<HTMLDivElement | null>(null)
let orderStatusChart: echarts.ECharts | null = null

const userRegTrendData = ref<UserRegistrationTrendVO[]>([])
const userRegChartRef = ref<HTMLDivElement | null>(null)
let userRegChart: echarts.ECharts | null = null

const loading = ref(false)

async function fetchOverview() {
  overviewLoading.value = true
  try {
    const res: any = await getDashboardOverview()
    overview.value = res.data || overview.value
  } catch {
  } finally {
    overviewLoading.value = false
  }
}

async function fetchSalesTrend() {
  try {
    const res: any = await getSalesTrend(7)
    salesTrendData.value = res.data || []
    await nextTick()
    renderSalesChart()
  } catch {
  }
}

async function fetchTopProducts() {
  topProductsLoading.value = true
  try {
    const res: any = await getTopProducts(10)
    topProducts.value = res.data || []
  } catch {
  } finally {
    topProductsLoading.value = false
  }
}

async function fetchOrderStatus() {
  try {
    const res: any = await getOrderStatusDistribution()
    orderStatusData.value = res.data || []
    await nextTick()
    renderOrderStatusChart()
  } catch {
  }
}

async function fetchUserRegTrend() {
  try {
    const res: any = await getUserRegistrationTrend(7)
    userRegTrendData.value = res.data || []
    await nextTick()
    renderUserRegChart()
  } catch {
  }
}

function renderSalesChart() {
  if (!salesChartRef.value) return
  salesChart = echarts.init(salesChartRef.value)
  const dates = salesTrendData.value.map((d) => d.date)
  const orderCounts = salesTrendData.value.map((d) => d.orderCount)
  const salesAmounts = salesTrendData.value.map((d) => d.salesAmount)

  salesChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['订单数', '销售额'] },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: { type: 'category', boundaryGap: false, data: dates },
    yAxis: [
      { type: 'value', name: '订单数', position: 'left' },
      { type: 'value', name: '销售额 (元)', position: 'right' },
    ],
    series: [
      {
        name: '订单数',
        type: 'line',
        data: orderCounts,
        smooth: true,
        yAxisIndex: 0,
        itemStyle: { color: '#409eff' },
        areaStyle: { color: 'rgba(64,158,255,0.1)' },
      },
      {
        name: '销售额',
        type: 'line',
        data: salesAmounts,
        smooth: true,
        yAxisIndex: 1,
        itemStyle: { color: '#67c23a' },
        areaStyle: { color: 'rgba(103,194,58,0.1)' },
      },
    ],
  })
}

function renderOrderStatusChart() {
  if (!orderStatusChartRef.value) return
  orderStatusChart = echarts.init(orderStatusChartRef.value)
  const pieData = orderStatusData.value.map((d) => ({
    name: d.statusName,
    value: d.count,
  }))

  orderStatusChart.setOption({
    tooltip: { trigger: 'item', formatter: '{a} <br/>{b}: {c} ({d}%)' },
    legend: { orient: 'vertical', left: 'left', top: 'middle' },
    series: [
      {
        name: '订单状态',
        type: 'pie',
        radius: ['40%', '70%'],
        center: ['60%', '50%'],
        avoidLabelOverlap: false,
        label: { show: false, position: 'center' },
        emphasis: {
          label: { show: true, fontSize: 16, fontWeight: 'bold' },
        },
        labelLine: { show: false },
        data: pieData,
      },
    ],
  })
}

function renderUserRegChart() {
  if (!userRegChartRef.value) return
  userRegChart = echarts.init(userRegChartRef.value)
  const dates = userRegTrendData.value.map((d) => d.date)
  const counts = userRegTrendData.value.map((d) => d.count)

  userRegChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: '3%', right: '4%', bottom: '3%', containLabel: true },
    xAxis: { type: 'category', boundaryGap: false, data: dates },
    yAxis: { type: 'value', name: '注册人数' },
    series: [
      {
        name: '新增注册',
        type: 'line',
        data: counts,
        smooth: true,
        itemStyle: { color: '#e6a23c' },
        areaStyle: { color: 'rgba(230,162,60,0.15)' },
      },
    ],
  })
}

function handleResize() {
  salesChart?.resize()
  orderStatusChart?.resize()
  userRegChart?.resize()
}

onMounted(() => {
  loading.value = true
  Promise.all([
    fetchOverview(),
    fetchSalesTrend(),
    fetchTopProducts(),
    fetchOrderStatus(),
    fetchUserRegTrend(),
  ]).finally(() => {
    loading.value = false
  })
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  salesChart?.dispose()
  orderStatusChart?.dispose()
  userRegChart?.dispose()
})
</script>

<template>
  <div v-loading="loading" class="dashboard-page">
    <el-row :gutter="20" class="stat-row">
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card stat-card--blue">
          <div class="stat-card__content">
            <div class="stat-card__icon">
              <el-icon :size="32"><User /></el-icon>
            </div>
            <div class="stat-card__info">
              <p class="stat-card__label">总用户数</p>
              <p class="stat-card__value">{{ overview.totalUsers.toLocaleString() }}</p>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card stat-card--green">
          <div class="stat-card__content">
            <div class="stat-card__icon">
              <el-icon :size="32"><ShoppingCart /></el-icon>
            </div>
            <div class="stat-card__info">
              <p class="stat-card__label">总订单数</p>
              <p class="stat-card__value">{{ overview.totalOrders.toLocaleString() }}</p>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card stat-card--orange">
          <div class="stat-card__content">
            <div class="stat-card__icon">
              <el-icon :size="32"><Money /></el-icon>
            </div>
            <div class="stat-card__info">
              <p class="stat-card__label">总销售额</p>
              <p class="stat-card__value">{{ formatPrice(overview.totalSales) }}</p>
            </div>
          </div>
        </el-card>
      </el-col>
      <el-col :span="6">
        <el-card shadow="hover" class="stat-card stat-card--purple">
          <div class="stat-card__content">
            <div class="stat-card__icon">
              <el-icon :size="32"><Timer /></el-icon>
            </div>
            <div class="stat-card__info">
              <p class="stat-card__label">今日订单</p>
              <p class="stat-card__value">{{ overview.todayOrders.toLocaleString() }}</p>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="hover" class="chart-card">
      <template #header>
        <span class="chart-card__title">销售趋势（近7天）</span>
      </template>
      <div ref="salesChartRef" class="chart-container" />
    </el-card>

    <el-row :gutter="20">
      <el-col :span="10">
        <el-card shadow="hover" class="chart-card">
          <template #header>
            <span class="chart-card__title">商品销量排行 TOP 10</span>
          </template>
          <el-table v-loading="topProductsLoading" :data="topProducts" stripe size="small" max-height="360">
            <el-table-column type="index" label="#" width="40" />
            <el-table-column prop="productName" label="商品名称" min-width="120" show-overflow-tooltip />
            <el-table-column prop="totalQuantity" label="销量" width="80" align="right" />
            <el-table-column label="销售额" width="100" align="right">
              <template #default="{ row }">
                {{ formatPrice(row.totalAmount) }}
              </template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
      <el-col :span="7">
        <el-card shadow="hover" class="chart-card">
          <template #header>
            <span class="chart-card__title">订单状态分布</span>
          </template>
          <div ref="orderStatusChartRef" class="chart-container" />
        </el-card>
      </el-col>
      <el-col :span="7">
        <el-card shadow="hover" class="chart-card">
          <template #header>
            <span class="chart-card__title">用户注册趋势（近7天）</span>
          </template>
          <div ref="userRegChartRef" class="chart-container" />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.dashboard-page {
  width: 100%;
}

.stat-row {
  margin-bottom: 20px;
}

.stat-card {
  border-radius: 8px;
  border: none;
}

.stat-card__content {
  display: flex;
  align-items: center;
  gap: 16px;
}

.stat-card__icon {
  width: 56px;
  height: 56px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.stat-card__info {
  flex: 1;
  min-width: 0;
}

.stat-card__label {
  font-size: 14px;
  color: #909399;
  margin-bottom: 4px;
}

.stat-card__value {
  font-size: 24px;
  font-weight: 700;
  color: #303133;
}

.stat-card--blue .stat-card__icon {
  background: rgba(64, 158, 255, 0.1);
  color: #409eff;
}

.stat-card--green .stat-card__icon {
  background: rgba(103, 194, 58, 0.1);
  color: #67c23a;
}

.stat-card--orange .stat-card__icon {
  background: rgba(230, 162, 60, 0.1);
  color: #e6a23c;
}

.stat-card--purple .stat-card__icon {
  background: rgba(144, 116, 204, 0.1);
  color: #9074cc;
}

.chart-card {
  margin-bottom: 20px;
  border-radius: 8px;
}

.chart-card__title {
  font-size: 16px;
  font-weight: 600;
  color: #303133;
}

.chart-container {
  width: 100%;
  height: 360px;
}
</style>
