<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getAdminSeckillList,
  createSeckill,
  updateSeckill,
  updateSeckillStatus,
  deleteSeckill,
} from '@/api/admin/seckill'
import type { SeckillRequest } from '@/api/admin/seckill'
import type { SeckillProduct } from '@/types/api'
import { formatPrice, formatDateTime } from '@/utils/format'
import SeckillFormDialog from './SeckillFormDialog.vue'

// 表格数据（秒杀列表非分页，一次性加载全部）
const tableData = ref<SeckillProduct[]>([])
const loading = ref(false)

// 弹窗控制
const dialogVisible = ref(false)
const editData = ref<SeckillProduct | null>(null)

// 秒杀状态映射
const seckillStatusMap: Record<number, { text: string; type: string }> = {
  0: { text: '未开始', type: 'info' },
  1: { text: '进行中', type: 'success' },
  2: { text: '已结束', type: 'warning' },
}

function getSeckillStatusText(status: number): string {
  return seckillStatusMap[status]?.text ?? '未知'
}

function getSeckillStatusType(status: number): string {
  return seckillStatusMap[status]?.type ?? 'info'
}

// 加载秒杀列表
async function fetchList() {
  loading.value = true
  try {
    const res: any = await getAdminSeckillList()
    tableData.value = res.data
  } finally {
    loading.value = false
  }
}

// 打开创建弹窗
function handleCreate() {
  editData.value = null
  dialogVisible.value = true
}

// 打开编辑弹窗
function handleEdit(row: SeckillProduct) {
  editData.value = row
  dialogVisible.value = true
}

// 提交创建/编辑
async function handleSubmit(data: SeckillRequest) {
  try {
    if (editData.value) {
      // 编辑模式
      await updateSeckill(editData.value.id, data)
      ElMessage.success('更新成功')
    } else {
      // 创建模式
      await createSeckill(data)
      ElMessage.success('创建成功')
    }
    dialogVisible.value = false
    fetchList()
  } catch {
    // error handled by interceptor
  }
}

// 修改秒杀状态
async function handleStatusChange(row: SeckillProduct, newStatus: number) {
  await ElMessageBox.confirm(
    `确认将秒杀活动状态变更为 "${getSeckillStatusText(newStatus)}"？`,
    '状态变更确认',
    {
      confirmButtonText: '确认',
      cancelButtonText: '取消',
      type: 'warning',
    }
  )
  try {
    await updateSeckillStatus(row.id, newStatus)
    ElMessage.success('状态更新成功')
    fetchList()
  } catch {
    // error handled by interceptor
  }
}

// 删除秒杀活动
async function handleDelete(row: SeckillProduct) {
  await ElMessageBox.confirm(
    '确认删除该秒杀活动？此操作不可撤销。',
    '删除确认',
    {
      confirmButtonText: '确认删除',
      cancelButtonText: '取消',
      type: 'danger',
    }
  )
  try {
    await deleteSeckill(row.id)
    ElMessage.success('删除成功')
    fetchList()
  } catch {
    // error handled by interceptor
  }
}

onMounted(() => {
  fetchList()
})
</script>

<template>
  <div class="seckill-manage">
    <el-card shadow="never">
      <div style="margin-bottom: 16px; display: flex; justify-content: space-between; align-items: center">
        <span style="font-size: 16px; font-weight: 600">秒杀活动管理</span>
        <el-button type="primary" @click="handleCreate">创建秒杀活动</el-button>
      </div>

      <el-table :data="tableData" v-loading="loading" stripe border style="width: 100%">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="productId" label="商品ID" width="90" />
        <el-table-column prop="skuId" label="SKU ID" width="90" />
        <el-table-column label="秒杀价格" width="120" align="right">
          <template #default="{ row }">
            <span style="color: #f56c6c; font-weight: 600">{{ formatPrice(row.seckillPrice) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="totalStock" label="总库存" width="90" align="center" />
        <el-table-column prop="availableStock" label="可用库存" width="100" align="center" />
        <el-table-column label="开始时间" width="180">
          <template #default="{ row }">{{ formatDateTime(row.startTime) }}</template>
        </el-table-column>
        <el-table-column label="结束时间" width="180">
          <template #default="{ row }">{{ formatDateTime(row.endTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="getSeckillStatusType(row.status) as any" size="small">
              {{ getSeckillStatusText(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="240" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleEdit(row)">
              编辑
            </el-button>
            <el-dropdown trigger="click" @command="(cmd: number) => handleStatusChange(row, cmd)">
              <el-button type="warning" link size="small" style="margin-left: 8px">
                状态 <el-icon><arrow-down /></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item :command="0" :disabled="row.status === 0">
                    未开始
                  </el-dropdown-item>
                  <el-dropdown-item :command="1" :disabled="row.status === 1">
                    进行中
                  </el-dropdown-item>
                  <el-dropdown-item :command="2" :disabled="row.status === 2">
                    已结束
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <el-button type="danger" link size="small" @click="handleDelete(row)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 秒杀创建/编辑弹窗 -->
    <SeckillFormDialog
      v-model:visible="dialogVisible"
      :edit-data="editData"
      @submit="handleSubmit"
    />
  </div>
</template>

<style scoped>
.seckill-manage {
  padding: 0;
}
</style>
