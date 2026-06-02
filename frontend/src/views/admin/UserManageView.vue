<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance } from 'element-plus'
import { getAdminUsers, getAdminUserDetail, updateUserStatus } from '@/api/admin/user'
import type { User } from '@/types/api'
import { formatDateTime } from '@/utils/format'

// 搜索表单
const searchFormRef = ref<FormInstance>()
const searchForm = reactive({
  username: '',
  phone: '',
  status: undefined as number | undefined,
  role: '',
})

const statusOptions = [
  { label: '启用', value: 1 },
  { label: '禁用', value: 0 },
]

const roleOptions = [
  { label: '普通用户', value: 'USER' },
  { label: '管理员', value: 'ADMIN' },
]

// 表格数据
const tableData = ref<User[]>([])
const loading = ref(false)
const pagination = reactive({
  current: 1,
  size: 10,
  total: 0,
})

// 用户详情弹窗
const detailVisible = ref(false)
const detailData = ref<User | null>(null)
const detailLoading = ref(false)

// 加载用户列表
async function fetchUsers() {
  loading.value = true
  try {
    const res: any = await getAdminUsers({
      pageNum: pagination.current,
      pageSize: pagination.size,
      username: searchForm.username || undefined,
      phone: searchForm.phone || undefined,
      status: searchForm.status ?? undefined,
      role: searchForm.role || undefined,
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
  fetchUsers()
}

// 重置搜索
function handleReset() {
  searchForm.username = ''
  searchForm.phone = ''
  searchForm.status = undefined
  searchForm.role = ''
  handleSearch()
}

// 分页变化
function handlePageChange(page: number) {
  pagination.current = page
  fetchUsers()
}

function handleSizeChange(size: number) {
  pagination.size = size
  pagination.current = 1
  fetchUsers()
}

// 查看用户详情
async function handleViewDetail(row: User) {
  detailVisible.value = true
  detailLoading.value = true
  try {
    const res: any = await getAdminUserDetail(row.id)
    detailData.value = res.data
  } finally {
    detailLoading.value = false
  }
}

// 切换用户状态（启用/禁用）
async function handleToggleStatus(row: User) {
  const newStatus = row.status === 1 ? 0 : 1
  const actionText = newStatus === 1 ? '启用' : '禁用'
  await ElMessageBox.confirm(
    `确认${actionText}用户 "${row.username}"？`,
    `${actionText}确认`,
    {
      confirmButtonText: `确认${actionText}`,
      cancelButtonText: '取消',
      type: 'warning',
    }
  )
  try {
    await updateUserStatus(row.id, newStatus)
    ElMessage.success(`${actionText}成功`)
    fetchUsers()
  } catch {
    // error handled by interceptor
  }
}

onMounted(() => {
  fetchUsers()
})
</script>

<template>
  <div class="user-manage">
    <el-card shadow="never" class="search-card">
      <el-form ref="searchFormRef" :model="searchForm" inline>
        <el-form-item label="用户名">
          <el-input
            v-model="searchForm.username"
            placeholder="请输入用户名"
            clearable
            style="width: 180px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="手机号">
          <el-input
            v-model="searchForm.phone"
            placeholder="请输入手机号"
            clearable
            style="width: 160px"
            @keyup.enter="handleSearch"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-select
            v-model="searchForm.status"
            placeholder="全部"
            clearable
            style="width: 120px"
          >
            <el-option
              v-for="item in statusOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="角色">
          <el-select
            v-model="searchForm.role"
            placeholder="全部"
            clearable
            style="width: 120px"
          >
            <el-option
              v-for="item in roleOptions"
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
        <el-table-column prop="username" label="用户名" width="140" show-overflow-tooltip />
        <el-table-column prop="nickname" label="昵称" width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.nickname || '-' }}</template>
        </el-table-column>
        <el-table-column prop="email" label="邮箱" width="200" show-overflow-tooltip>
          <template #default="{ row }">{{ row.email || '-' }}</template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="140">
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column label="角色" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.role === 'ADMIN' ? 'danger' : 'info'" size="small">
              {{ row.role === 'ADMIN' ? '管理员' : '普通用户' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">
              {{ row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="注册时间" width="180">
          <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right" align="center">
          <template #default="{ row }">
            <el-button type="primary" link size="small" @click="handleViewDetail(row)">
              详情
            </el-button>
            <el-button
              :type="row.status === 1 ? 'warning' : 'success'"
              link
              size="small"
              @click="handleToggleStatus(row)"
            >
              {{ row.status === 1 ? '禁用' : '启用' }}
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

    <!-- 用户详情弹窗 -->
    <el-dialog v-model="detailVisible" title="用户详情" width="500px" destroy-on-close>
      <div v-loading="detailLoading">
        <template v-if="detailData">
          <el-descriptions :column="1" border>
            <el-descriptions-item label="用户ID">{{ detailData.id }}</el-descriptions-item>
            <el-descriptions-item label="用户名">{{ detailData.username }}</el-descriptions-item>
            <el-descriptions-item label="昵称">{{ detailData.nickname || '-' }}</el-descriptions-item>
            <el-descriptions-item label="邮箱">{{ detailData.email || '-' }}</el-descriptions-item>
            <el-descriptions-item label="手机号">{{ detailData.phone || '-' }}</el-descriptions-item>
            <el-descriptions-item label="角色">
              <el-tag :type="detailData.role === 'ADMIN' ? 'danger' : 'info'" size="small">
                {{ detailData.role === 'ADMIN' ? '管理员' : '普通用户' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="detailData.status === 1 ? 'success' : 'danger'" size="small">
                {{ detailData.status === 1 ? '启用' : '禁用' }}
              </el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="注册时间">{{ formatDateTime(detailData.createTime) }}</el-descriptions-item>
            <el-descriptions-item label="更新时间">{{ formatDateTime(detailData.updateTime) }}</el-descriptions-item>
          </el-descriptions>
        </template>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.user-manage {
  padding: 0;
}
.search-card :deep(.el-form-item) {
  margin-bottom: 0;
}
</style>
