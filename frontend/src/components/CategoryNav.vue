<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getCategoryTree } from '@/api/product'
import type { CategoryTreeItem } from '@/types/api'

const emit = defineEmits<{
  select: [categoryId: number, categoryName: string]
}>()

const categories = ref<CategoryTreeItem[]>([])
const expandedKeys = ref<number[]>([])
const loading = ref(false)

async function fetchCategories() {
  loading.value = true
  try {
    const res = await getCategoryTree() as any
    categories.value = res.data || []
  } catch {
    // error handled by interceptor
  } finally {
    loading.value = false
  }
}

function handleNodeClick(data: CategoryTreeItem) {
  // Emit for all nodes
  emit('select', data.id, data.name)
}

onMounted(() => {
  fetchCategories()
})
</script>

<template>
  <div class="category-nav">
    <div class="category-nav__header">
      <el-icon><Grid /></el-icon>
      <span>商品分类</span>
    </div>
    <el-tree
      v-loading="loading"
      :data="categories"
      :props="{ label: 'name', children: 'children' }"
      node-key="id"
      highlight-current
      default-expand-all
      @node-click="handleNodeClick"
    >
      <template #default="{ data }">
        <span class="category-node">
          <el-icon v-if="data.icon" class="category-node__icon">
            <component :is="data.icon" />
          </el-icon>
          <span class="category-node__label">{{ data.name }}</span>
        </span>
      </template>
    </el-tree>
  </div>
</template>

<style scoped>
.category-nav {
  background: #fff;
  border-radius: 4px;
  padding: 12px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}

.category-nav__header {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 16px;
  font-weight: 600;
  color: #333;
  padding-bottom: 12px;
  border-bottom: 1px solid #ebeef5;
  margin-bottom: 8px;
}

.category-node {
  display: flex;
  align-items: center;
  gap: 4px;
  font-size: 14px;
}

.category-node__icon {
  font-size: 14px;
  color: #909399;
}

.category-node__label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

:deep(.el-tree-node__content) {
  height: 32px;
}

:deep(.el-tree-node.is-current > .el-tree-node__content) {
  color: #409eff;
}
</style>
