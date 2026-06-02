<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Picture } from '@element-plus/icons-vue'
import type { Product } from '@/types/api'
import { getAdminProductList, deleteProduct, updateProductStatus } from '@/api/admin/product'
import { getCategoryList } from '@/api/admin/category'
import type { Category } from '@/types/api'
import { formatPrice, formatDateTime } from '@/utils/format'
import { resolveImageUrl, PLACEHOLDER_IMAGE } from '@/utils/image'

const router = useRouter()

const filterName = ref('')
const filterCategoryId = ref<number | undefined>(undefined)
const filterStatus = ref<number | undefined>(undefined)
const categories = ref<Category[]>([])

const products = ref<Product[]>([])
const total = ref(0)
const loading = ref(false)

const currentPage = ref(1)
const pageSize = ref(10)

async function fetchCategories() {
  try {
    const res: any = await getCategoryList()
    categories.value = res.data || []
  } catch {}
}

async function fetchProducts() {
  loading.value = true
  try {
    const res: any = await getAdminProductList({
      pageNum: currentPage.value,
      pageSize: pageSize.value,
      name: filterName.value || undefined,
      categoryId: filterCategoryId.value,
      status: filterStatus.value,
    })
    products.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch {} finally {
    loading.value = false
  }
}

function handleSearch() {
  currentPage.value = 1
  fetchProducts()
}

function handleReset() {
  filterName.value = ''
  filterCategoryId.value = undefined
  filterStatus.value = undefined
  currentPage.value = 1
  fetchProducts()
}

function handlePageChange(page: number) {
  currentPage.value = page
  fetchProducts()
}

function handleSizeChange(size: number) {
  pageSize.value = size
  currentPage.value = 1
  fetchProducts()
}

function handleCreate() {
  router.push('/admin/products/create')
}

function handleEdit(row: Product) {
  router.push(`/admin/products/edit/${row.id}`)
}

async function handleToggleStatus(row: Product) {
  const newStatus = row.status === 1 ? 0 : 1
  const actionText = newStatus === 1 ? '上架' : '下架'
  try {
    await ElMessageBox.confirm(`确认${actionText}商品「${row.name}」？`, '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning',
    })
    await updateProductStatus(row.id, newStatus)
    ElMessage.success(`${actionText}成功`)
    fetchProducts()
  } catch {}
}

async function handleDelete(row: Product) {
  try {
    await ElMessageBox.confirm(`确认删除商品「${row.name}」？删除后不可恢复。`, '警告', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'error',
    })
    await deleteProduct(row.id)
    ElMessage.success('删除成功')
    if (products.value.length === 1 && currentPage.value > 1) {
      currentPage.value -= 1
    }
    fetchProducts()
  } catch {}
}

function getStatusTagType(status: number): 'success' | 'info' {
  return status === 1 ? 'success' : 'info'
}

function getStatusText(status: number): string {
  return status === 1 ? '已上架' : '已下架'
}

onMounted(() => {
  fetchCategories()
  fetchProducts()
})
</script>

<template>
  <div class="product-manage-page">
    <el-card shadow="hover" class="filter-card">
      <el-row :gutter="16" align="middle">
        <el-col :span="5">
          <el-input v-model="filterName" placeholder="商品名称" clearable @keyup.enter="handleSearch" />
        </el-col>
        <el-col :span="4">
          <el-select v-model="filterCategoryId" placeholder="选择分类" clearable style="width: 100%">
            <el-option v-for="cat in categories" :key="cat.id" :label="cat.name" :value="cat.id" />
          </el-select>
        </el-col>
        <el-col :span="3">
          <el-select v-model="filterStatus" placeholder="状态" clearable style="width: 100%">
            <el-option label="已上架" :value="1" />
            <el-option label="已下架" :value="0" />
          </el-select>
        </el-col>
        <el-col :span="6">
          <el-button type="primary" @click="handleSearch">搜索</el-button>
          <el-button @click="handleReset">重置</el-button>
        </el-col>
        <el-col :span="6" style="text-align: right">
          <el-button type="primary" @click="handleCreate">创建商品</el-button>
        </el-col>
      </el-row>
    </el-card>

    <el-card shadow="hover" class="table-card">
      <el-table v-loading="loading" :data="products" stripe border style="width: 100%">
        <el-table-column prop="id" label="ID" width="70" align="center" />
        <el-table-column label="主图" width="80" align="center">
          <template #default="{ row }">
            <el-image :src="resolveImageUrl(row.mainImage) || PLACEHOLDER_IMAGE" fit="cover" style="width: 50px; height: 50px; border-radius: 4px">
              <template #error>
                <div style="width:50px;height:50px;display:flex;align-items:center;justify-content:center;background:#f5f7fa;color:#c0c4cc">
                  <el-icon><Picture /></el-icon>
                </div>
              </template>
            </el-image>
          </template>
        </el-table-column>
        <el-table-column prop="name" label="商品名称" min-width="180" show-overflow-tooltip />
        <el-table-column label="价格" width="100" align="right">
          <template #default="{ row }">
            {{ formatPrice(row.price) }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="getStatusTagType(row.status)" size="small">
              {{ getStatusText(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="saleCount" label="销量" width="80" align="right" />
        <el-table-column label="创建时间" width="170" align="center">
          <template #default="{ row }">
            {{ formatDateTime(row.createTime) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" align="center" fixed="right">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button text :type="row.status === 1 ? 'warning' : 'success'" size="small" @click="handleToggleStatus(row)">
              {{ row.status === 1 ? '下架' : '上架' }}
            </el-button>
            <el-button text type="danger" size="small" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="currentPage"
          v-model:page-size="pageSize"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          @current-change="handlePageChange"
          @size-change="handleSizeChange"
        />
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.product-manage-page {
  width: 100%;
}

.filter-card {
  margin-bottom: 16px;
  border-radius: 8px;
}

.table-card {
  border-radius: 8px;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
  padding-top: 16px;
}
</style>
