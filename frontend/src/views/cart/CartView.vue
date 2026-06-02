<script setup lang="ts">
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { Delete, ShoppingCart } from '@element-plus/icons-vue'
import { useCartStore } from '@/stores/cart'
import { formatPrice } from '@/utils/format'
import { resolveImageUrl, PLACEHOLDER_IMAGE } from '@/utils/image'

const router = useRouter()
const cartStore = useCartStore()

onMounted(() => {
  cartStore.fetchCart()
})

/** Toggle single item checked */
function handleCheckChange(row: any) {
  cartStore.toggleCheck(row.id, row.checked === 1)
}

/** Quantity changed */
function handleQuantityChange(row: any, val: number | undefined) {
  if (val && val >= 1) {
    cartStore.updateQuantity(row.id, val)
  }
}

/** Delete single item */
async function handleDelete(row: any) {
  try {
    await ElMessageBox.confirm('确定要删除该商品吗？', '提示', { type: 'warning' })
    await cartStore.removeItems([row.id])
  } catch {
    // cancelled
  }
}

/** Delete selected items */
async function handleDeleteSelected() {
  if (cartStore.selectedCount === 0) return
  try {
    await ElMessageBox.confirm(`确定要删除选中的 ${cartStore.selectedCount} 件商品吗？`, '提示', { type: 'warning' })
    const ids = cartStore.selectedItems.map((item) => item.id)
    await cartStore.removeItems(ids)
  } catch {
    // cancelled
  }
}

/** Toggle select-all */
function handleCheckAll(val: boolean) {
  cartStore.toggleCheckAll(val)
}

/** Go to checkout */
function goCheckout() {
  router.push('/order/checkout')
}

/** Go to product detail */
function goProduct(id: number) {
  router.push(`/products/${id}`)
}
</script>

<template>
  <div class="cart-page">
    <h2 class="page-title">
      <el-icon><ShoppingCart /></el-icon>
      购物车
    </h2>

    <template v-if="cartStore.cartItems.length > 0">
      <el-table
        :data="cartStore.cartItems"
        style="width: 100%"
        @selection-change="() => {}"
      >
        <!-- Checkbox column -->
        <el-table-column width="55" align="center">
          <template #header>
            <el-checkbox
              :model-value="cartStore.isAllChecked"
              @change="handleCheckAll"
            />
          </template>
          <template #default="{ row }">
            <el-checkbox
              :model-value="row.checked === 1"
              @change="handleCheckChange(row)"
            />
          </template>
        </el-table-column>

        <!-- Product info -->
        <el-table-column label="商品" min-width="300">
          <template #default="{ row }">
            <div class="product-cell">
              <el-image
                :src="resolveImageUrl(row.productImage) || PLACEHOLDER_IMAGE"
                class="product-image"
                fit="cover"
                @click="goProduct(row.productId)"
              />
              <div class="product-info">
                <router-link :to="`/products/${row.productId}`" class="product-name">
                  {{ row.productName }}
                </router-link>
                <span class="sku-name">{{ row.skuName }}</span>
              </div>
            </div>
          </template>
        </el-table-column>

        <!-- Unit price -->
        <el-table-column label="单价" width="120" align="center">
          <template #default="{ row }">
            <span class="price">{{ formatPrice(row.skuPrice) }}</span>
          </template>
        </el-table-column>

        <!-- Quantity -->
        <el-table-column label="数量" width="160" align="center">
          <template #default="{ row }">
            <el-input-number
              :model-value="row.quantity"
              :min="1"
              :max="row.skuStock"
              size="small"
              @change="(val: number | undefined) => handleQuantityChange(row, val)"
            />
          </template>
        </el-table-column>

        <!-- Subtotal -->
        <el-table-column label="小计" width="120" align="center">
          <template #default="{ row }">
            <span class="subtotal">{{ formatPrice(row.skuPrice * row.quantity) }}</span>
          </template>
        </el-table-column>

        <!-- Action -->
        <el-table-column label="操作" width="80" align="center">
          <template #default="{ row }">
            <el-button type="danger" text :icon="Delete" @click="handleDelete(row)" />
          </template>
        </el-table-column>
      </el-table>

      <!-- Bottom bar -->
      <div class="cart-bottom-bar">
        <div class="bottom-left">
          <el-checkbox
            :model-value="cartStore.isAllChecked"
            @change="handleCheckAll"
          >
            全选
          </el-checkbox>
          <el-button type="danger" text :disabled="cartStore.selectedCount === 0" @click="handleDeleteSelected">
            删除选中 ({{ cartStore.selectedCount }})
          </el-button>
        </div>
        <div class="bottom-right">
          <span class="selected-info">
            已选 <strong>{{ cartStore.selectedCount }}</strong> 件商品
          </span>
          <span class="total-price">
            合计：<strong>{{ formatPrice(cartStore.selectedTotalPrice) }}</strong>
          </span>
          <el-button
            type="primary"
            size="large"
            :disabled="cartStore.selectedCount === 0"
            @click="goCheckout"
          >
            去结算
          </el-button>
        </div>
      </div>
    </template>

    <!-- Empty state -->
    <el-empty v-else description="购物车是空的" />
  </div>
</template>

<style scoped>
.cart-page {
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

.product-cell {
  display: flex;
  align-items: center;
  gap: 12px;
}

.product-image {
  width: 80px;
  height: 80px;
  border-radius: 6px;
  cursor: pointer;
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
  line-height: 1.4;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.product-name:hover {
  color: #409eff;
}

.sku-name {
  font-size: 12px;
  color: #909399;
}

.price {
  color: #303133;
}

.subtotal {
  color: #f56c6c;
  font-weight: 600;
}

.cart-bottom-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 20px;
  background: #f5f7fa;
  border-radius: 0 0 8px 8px;
  margin-top: -1px;
  position: sticky;
  bottom: 0;
}

.bottom-left {
  display: flex;
  align-items: center;
  gap: 16px;
}

.bottom-right {
  display: flex;
  align-items: center;
  gap: 20px;
}

.selected-info {
  font-size: 14px;
  color: #606266;
}

.total-price {
  font-size: 16px;
  color: #303133;
}

.total-price strong {
  color: #f56c6c;
  font-size: 20px;
}
</style>
