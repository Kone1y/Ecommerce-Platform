<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useCartStore } from '@/stores/cart'
import { getAddressList } from '@/api/address'
import { createOrder, createPayment } from '@/api/order'
import type { UserAddress } from '@/types/api'
import { formatPrice } from '@/utils/format'
import { resolveImageUrl, PLACEHOLDER_IMAGE } from '@/utils/image'

const router = useRouter()
const cartStore = useCartStore()

const addresses = ref<UserAddress[]>([])
const selectedAddressId = ref<number | null>(null)
const remark = ref('')
const submitting = ref(false)

/** Items being checked out (snapshot from cart store) */
const checkoutItems = computed(() => cartStore.selectedItems)

/** Total amount */
const totalPrice = computed(() =>
  checkoutItems.value.reduce((sum, item) => sum + item.skuPrice * item.quantity, 0)
)

/** Selected address object */
const selectedAddress = computed(() =>
  addresses.value.find((a) => a.id === selectedAddressId.value)
)

/** Format address display */
function formatAddress(addr: UserAddress): string {
  return `${addr.province}${addr.city}${addr.district} ${addr.detail}`
}

onMounted(async () => {
  // Redirect if no items selected
  if (cartStore.selectedCount === 0) {
    ElMessage.warning('请先选择要结算的商品')
    router.replace('/cart')
    return
  }

  try {
    const res: any = await getAddressList()
    const list = res.data || []
    addresses.value = list
    // Auto-select default address
    const defaultAddr = list.find((a: UserAddress) => a.isDefault === 1)
    if (defaultAddr) {
      selectedAddressId.value = defaultAddr.id
    } else if (list.length > 0) {
      selectedAddressId.value = list[0].id
    }
  } catch {
    ElMessage.error('获取地址列表失败')
  }
})

/** Submit order */
async function handleSubmit() {
  if (!selectedAddressId.value) {
    ElMessage.warning('请选择收货地址')
    return
  }
  if (checkoutItems.value.length === 0) {
    ElMessage.warning('没有可结算的商品')
    return
  }

  submitting.value = true
  try {
    // 1. Create order
    const cartItemIds = checkoutItems.value.map((item) => item.id)
    const orderRes: any = await createOrder({
      cartItemIds,
      addressId: selectedAddressId.value!,
      remark: remark.value || undefined,
    })
    const order = orderRes.data
    const orderId = order.id
    const orderNo = order.orderNo

    // 2. Auto-create MOCK payment
    await createPayment({ orderId, paymentMethod: 'MOCK' })

    // 3. Refresh cart (server removes purchased items)
    await cartStore.fetchCart()

    // 4. Show success dialog
    ElMessageBox.alert(
      `订单号：${orderNo}`,
      '下单成功',
      {
        confirmButtonText: '查看订单',
        cancelButtonText: '继续购物',
        showCancelButton: true,
        type: 'success',
      }
    )
      .then(() => {
        router.push(`/orders/${orderId}`)
      })
      .catch(() => {
        router.push('/')
      })
  } catch (err: any) {
    ElMessage.error(err.message || '下单失败')
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="checkout-page">
    <h2 class="page-title">确认订单</h2>

    <!-- Address section -->
    <div class="section address-section">
      <h3 class="section-title">收货地址</h3>
      <div v-if="addresses.length === 0" class="no-address">
        <el-empty description="暂无收货地址" :image-size="60">
          <el-button type="primary" @click="router.push('/user/addresses')">添加地址</el-button>
        </el-empty>
      </div>
      <el-radio-group v-else v-model="selectedAddressId" class="address-list">
        <el-radio
          v-for="addr in addresses"
          :key="addr.id"
          :value="addr.id"
          class="address-item"
        >
          <div class="address-content">
            <span class="receiver-name">{{ addr.receiverName }}</span>
            <span class="phone">{{ addr.phone }}</span>
            <span class="address-text">{{ formatAddress(addr) }}</span>
            <el-tag v-if="addr.isDefault === 1" size="small" type="success">默认</el-tag>
          </div>
        </el-radio>
      </el-radio-group>
    </div>

    <!-- Items section -->
    <div class="section items-section">
      <h3 class="section-title">商品清单</h3>
      <el-table :data="checkoutItems" style="width: 100%">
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
            <span class="price">{{ formatPrice(row.skuPrice) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="数量" width="80" align="center">
          <template #default="{ row }">
            {{ row.quantity }}
          </template>
        </el-table-column>
        <el-table-column label="小计" width="120" align="center">
          <template #default="{ row }">
            <span class="subtotal">{{ formatPrice(row.skuPrice * row.quantity) }}</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <!-- Remark section -->
    <div class="section remark-section">
      <h3 class="section-title">订单备注</h3>
      <el-input
        v-model="remark"
        type="textarea"
        :rows="3"
        placeholder="选填，如有特殊要求可在此备注"
        maxlength="200"
        show-word-limit
      />
    </div>

    <!-- Order summary -->
    <div class="order-summary">
      <div class="summary-info">
        <span class="item-count">共 {{ checkoutItems.length }} 件商品</span>
        <span class="total-amount">
          应付总额：<strong>{{ formatPrice(totalPrice) }}</strong>
        </span>
      </div>
      <el-button
        type="danger"
        size="large"
        :loading="submitting"
        :disabled="!selectedAddressId || checkoutItems.length === 0"
        @click="handleSubmit"
      >
        提交订单
      </el-button>
    </div>
  </div>
</template>

<style scoped>
.checkout-page {
  padding: 0;
}

.page-title {
  font-size: 22px;
  font-weight: 600;
  margin-bottom: 20px;
  color: #303133;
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
}

/* Address styles */
.no-address {
  text-align: center;
  padding: 20px;
}

.address-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  width: 100%;
}

.address-item {
  width: 100%;
  margin-right: 0 !important;
  padding: 12px 16px;
  border: 1px solid #dcdfe6;
  border-radius: 8px;
  transition: border-color 0.2s;
}

.address-item:hover {
  border-color: #409eff;
}

.address-content {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.receiver-name {
  font-weight: 600;
  color: #303133;
}

.phone {
  color: #606266;
}

.address-text {
  color: #909399;
  font-size: 13px;
}

/* Product styles */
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
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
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

/* Order summary */
.order-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 20px;
  background: #fff;
  border-radius: 8px;
  border: 1px solid #ebeef5;
}

.summary-info {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
}

.item-count {
  font-size: 14px;
  color: #909399;
}

.total-amount {
  font-size: 16px;
  color: #303133;
}

.total-amount strong {
  color: #f56c6c;
  font-size: 22px;
}
</style>
