<script setup lang="ts">
import { ref, onMounted, reactive, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import type { Category } from '@/types/api'
import {
  getCategoryList,
  createCategory,
  updateCategory,
  deleteCategory,
  updateCategoryStatus,
  type CategoryRequest,
} from '@/api/admin/category'
import { formatDateTime } from '@/utils/format'

const categories = ref<Category[]>([])
const loading = ref(false)

const dialogVisible = ref(false)
const dialogTitle = computed(() => editingId.value ? '编辑分类' : '添加分类')
const editingId = ref<number | null>(null)
const formRef = ref<FormInstance>()
const formSubmitting = ref(false)

const form = reactive<CategoryRequest>({
  parentId: 0,
  name: '',
  icon: '',
  sort: 0,
})

const rules: FormRules = {
  name: [{ required: true, message: '请输入分类名称', trigger: 'blur' }],
}

const parentNameMap = computed(() => {
  const map: Record<number, string> = { 0: '根分类' }
  for (const cat of categories.value) {
    map[cat.id] = cat.name
  }
  return map
})

function getParentName(parentId: number): string {
  return parentNameMap.value[parentId] || `ID:${parentId}`
}

async function fetchCategories() {
  loading.value = true
  try {
    const res: any = await getCategoryList()
    categories.value = res.data || []
  } catch {} finally {
    loading.value = false
  }
}

function openAddDialog() {
  editingId.value = null
  form.parentId = 0
  form.name = ''
  form.icon = ''
  form.sort = 0
  dialogVisible.value = true
}

function openEditDialog(row: Category) {
  editingId.value = row.id
  form.parentId = row.parentId
  form.name = row.name
  form.icon = row.icon || ''
  form.sort = row.sort
  dialogVisible.value = true
}

function closeDialog() {
  dialogVisible.value = false
  formRef.value?.resetFields()
}

async function handleSubmit() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    ElMessage.warning('请填写必填字段')
    return
  }

  formSubmitting.value = true
  try {
    if (editingId.value) {
      await updateCategory(editingId.value, {
        parentId: form.parentId,
        name: form.name,
        icon: form.icon,
        sort: form.sort,
      })
      ElMessage.success('分类更新成功')
    } else {
      await createCategory({
        parentId: form.parentId,
        name: form.name,
        icon: form.icon,
        sort: form.sort,
      })
      ElMessage.success('分类创建成功')
    }
    closeDialog()
    fetchCategories()
  } catch {} finally {
    formSubmitting.value = false
  }
}

async function handleStatusChange(row: Category) {
  const newStatus = row.status === 1 ? 0 : 1
  try {
    await updateCategoryStatus(row.id, newStatus)
    ElMessage.success(newStatus === 1 ? '已启用' : '已禁用')
    fetchCategories()
  } catch {}
}

async function handleDelete(row: Category) {
  try {
    await ElMessageBox.confirm(
      `确认删除分类「${row.name}」？删除后不可恢复。`,
      '警告',
      { confirmButtonText: '确定删除', cancelButtonText: '取消', type: 'error' }
    )
    await deleteCategory(row.id)
    ElMessage.success('删除成功')
    fetchCategories()
  } catch {}
}

onMounted(() => {
  fetchCategories()
})
</script>

<template>
  <div class="category-manage-page">
    <el-card shadow="hover" class="header-card">
      <div class="header-card__content">
        <span class="header-card__title">分类管理</span>
        <el-button type="primary" @click="openAddDialog">添加根分类</el-button>
      </div>
    </el-card>

    <el-card shadow="hover" class="table-card">
      <el-table v-loading="loading" :data="categories" stripe border style="width: 100%" row-key="id">
        <el-table-column prop="id" label="ID" width="70" align="center" />
        <el-table-column prop="name" label="分类名称" min-width="160" show-overflow-tooltip />
        <el-table-column label="父分类" width="120">
          <template #default="{ row }">
            {{ getParentName(row.parentId) }}
          </template>
        </el-table-column>
        <el-table-column label="图标" width="100" align="center">
          <template #default="{ row }">
            <span v-if="row.icon" style="color: #c0c4cc">{{ row.icon }}</span>
            <span v-else style="color: #c0c4cc">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="sort" label="排序" width="80" align="center" />
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-switch
              :model-value="row.status === 1"
              inline-prompt
              active-text="启用"
              inactive-text="禁用"
              @change="handleStatusChange(row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="170" align="center">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" align="center" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="openEditDialog(row)">编辑</el-button>
            <el-button text type="danger" size="small" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="480px" @closed="closeDialog">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="父分类ID" prop="parentId">
          <el-input-number v-model="form.parentId" :min="0" :step="1" controls-position="right" style="width: 100%" />
          <div style="font-size: 12px; color: #909399; margin-top: 4px">输入 0 表示根分类</div>
        </el-form-item>
        <el-form-item label="名称" prop="name">
          <el-input v-model="form.name" placeholder="请输入分类名称" maxlength="50" show-word-limit />
        </el-form-item>
        <el-form-item label="图标" prop="icon">
          <el-input v-model="form.icon" placeholder="图标 URL（可选）" />
        </el-form-item>
        <el-form-item label="排序" prop="sort">
          <el-input-number v-model="form.sort" :min="0" :step="1" controls-position="right" style="width: 200px" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="closeDialog">取消</el-button>
        <el-button type="primary" :loading="formSubmitting" @click="handleSubmit">
          {{ editingId ? '更新' : '创建' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.category-manage-page {
  width: 100%;
}

.header-card {
  margin-bottom: 16px;
  border-radius: 8px;
}

.header-card__content {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.header-card__title {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
}

.table-card {
  border-radius: 8px;
}
</style>
