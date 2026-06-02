# Frontend Phase 3: 购物车 + 下单 + 支付 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现购物车 CRUD、确认下单、模拟支付、订单列表与详情页面
**Architecture:** 购物车使用 Pinia store 管理徽标数量，下单流程为 选地址→确认订单→创建订单→模拟支付→查看订单。所有接口通过 Axios 请求层调用。
**Tech Stack:** Vue 3 + TypeScript + Element Plus + Pinia + Axios

**Project Root:** `D:/AppCode/langchain/ecommerce-platform`
**Frontend Root:** `D:/AppCode/langchain/ecommerce-platform/frontend`

**Prerequisites:** Phase 1 complete (Axios request layer, user store, router, DefaultLayout). Routes already exist in `src/router/index.ts`. View stubs already exist. TypeScript types already defined in `src/types/api.ts`.

---

## File Structure

```
frontend/src/
  api/
    request.ts            (existing — Phase 1)
    auth.ts               (existing — Phase 1)
    product.ts            (existing — Phase 2)
    cart.ts               (new) — cart CRUD
    order.ts              (new) — order list, detail, cancel, complete
    address.ts            (new) — user addresses
  stores/
    user.ts               (existing — Phase 1)
    cart.ts               (new) — cart Pinia store with badge count
  layouts/
    DefaultLayout.vue     (modify) — add cart badge from store
  views/
    cart/
      CartView.vue        (modify) — full cart page
    order/
      CheckoutView.vue    (modify) — checkout with address + payment
      OrderListView.vue   (modify) — order list with status tabs
      OrderDetailView.vue (modify) — order detail page
  utils/
    format.ts             (existing — formatPrice, formatDateTime, getOrderStatusText/Color)
    image.ts              (existing — resolveImageUrl)
  types/
    api.ts                (existing — all types already defined)
```

---

## Task 1: API Layer — cart.ts, order.ts, address.ts

Create three API modules wrapping Axios calls for cart, order, and address endpoints.

### Backend API Reference

| Method | Path | Body/Query | Response |
|--------|------|-----------|----------|
| GET | `/api/cart` | — | `Result<List<CartItemVO>>` |
| POST | `/api/cart` | `{productId, skuId, quantity}` | `Result<void>` |
| PUT | `/api/cart/{id}` | `{quantity, checked}` | `Result<void>` |
| DELETE | `/api/cart` | `[id1, id2]` (JSON array body) | `Result<void>` |
| PUT | `/api/cart/checkAll` | `?checked=1` | `Result<void>` |
| POST | `/api/orders` | `{cartItemIds, addressId, remark}` | `Result<Order>` |
| GET | `/api/orders` | `?status=&page=1&size=10` | `Result<PageResult<OrderListVO>>` |
| GET | `/api/orders/{id}` | — | `Result<OrderDetailVO>` |
| PUT | `/api/orders/{id}/cancel` | — | `Result<void>` |
| PUT | `/api/orders/{id}/complete` | — | `Result<void>` |
| POST | `/api/payment` | `{orderId, paymentMethod}` | `Result<PaymentRecord>` |
| GET | `/api/addresses` | — | `Result<List<UserAddress>>` |
| GET | `/api/addresses/default` | — | `Result<UserAddress>` |

**Note on DELETE /api/cart:** The backend expects a JSON array body (not query params). Use `request.delete('/api/cart', { data: ids })` to send a body with DELETE.

**Note on response interceptor:** `src/api/request.ts` unwraps `response.data` in the success handler, so API functions receive `Result<T>` directly (not AxiosResponse). When accessing the payload, use `res.data`.

- [ ] **Step 1: Create `frontend/src/api/cart.ts`**

```typescript
import request from './request'
import type { Result, CartItemVO } from '@/types/api'

/** Add item to cart */
export function addCartItem(data: { productId: number; skuId: number; quantity: number }): Promise<Result<void>> {
  return request.post('/api/cart', data)
}

/** Get cart list */
export function getCartList(): Promise<Result<CartItemVO[]>> {
  return request.get('/api/cart')
}

/** Update cart item quantity or checked status */
export function updateCartItem(id: number, data: { quantity?: number; checked?: number }): Promise<Result<void>> {
  return request.put(`/api/cart/${id}`, data)
}

/** Remove cart items by id list (JSON array body) */
export function removeCartItems(ids: number[]): Promise<Result<void>> {
  return request.delete('/api/cart', { data: ids })
}

/** Toggle check-all for cart items */
export function checkAllCartItems(checked: number): Promise<Result<void>> {
  return request.put(`/api/cart/checkAll`, null, { params: { checked } })
}
```

- [ ] **Step 2: Create `frontend/src/api/order.ts`**

```typescript
import request from './request'
import type { Result, Order, OrderListVO, OrderDetailVO, CreateOrderRequest, PaymentRecord, PageResult } from '@/types/api'

/** Create order from selected cart items */
export function createOrder(data: CreateOrderRequest): Promise<Result<Order>> {
  return request.post('/api/orders', data)
}

/** Get order list (paginated, optional status filter) */
export function getOrderList(params: { status?: number; page: number; size: number }): Promise<Result<PageResult<OrderListVO>>> {
  return request.get('/api/orders', { params })
}

/** Get order detail */
export function getOrderDetail(id: number): Promise<Result<OrderDetailVO>> {
  return request.get(`/api/orders/${id}`)
}

/** Cancel order */
export function cancelOrder(id: number): Promise<Result<void>> {
  return request.put(`/api/orders/${id}/cancel`)
}

/** Complete order (confirm receipt) */
export function completeOrder(id: number): Promise<Result<void>> {
  return request.put(`/api/orders/${id}/complete`)
}

/** Create payment (MOCK) */
export function createPayment(data: { orderId: number; paymentMethod: string }): Promise<Result<PaymentRecord>> {
  return request.post('/api/payment', data)
}
```

- [ ] **Step 3: Create `frontend/src/api/address.ts`**

```typescript
import request from './request'
import type { Result, UserAddress } from '@/types/api'

/** Get user address list */
export function getAddressList(): Promise<Result<UserAddress[]>> {
  return request.get('/api/addresses')
}

/** Get user default address */
export function getDefaultAddress(): Promise<Result<UserAddress>> {
  return request.get('/api/addresses/default')
}
```

- [ ] **Step 4: Commit**

```
git add src/api/cart.ts src/api/order.ts src/api/address.ts
git commit -m "feat: add cart, order, and address API modules"
```

---

## Task 2: Pinia Cart Store (`src/stores/cart.ts`)

Create a Pinia store that manages cart items in memory, exposes a `cartCount` computed for the header badge, and wraps all cart API actions.

**Key decisions:**
- `cartItems` is a `ref<CartItemVO[]>` in memory. On login / app init, call `fetchCart()` to load from backend.
- `cartCount` = `cartItems.value.length`. Used by `DefaultLayout.vue` header badge.
- `selectedItems` = computed filtering `cartItems` where `checked === 1`.
- `selectedTotalPrice` = computed sum of `quantity * skuPrice` for selected items.
- All mutations go through API calls, then refresh the full list.
- After creating an order, call `fetchCart()` to refresh (items are removed server-side after checkout).

- [ ] **Step 1: Create `frontend/src/stores/cart.ts`**

```typescript
import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import type { CartItemVO } from '@/types/api'
import { getCartList, addCartItem, updateCartItem, removeCartItems, checkAllCartItems } from '@/api/cart'

export const useCartStore = defineStore('cart', () => {
  /** Cart item list */
  const cartItems = ref<CartItemVO[]>([])

  /** Total item count (for header badge) */
  const cartCount = computed(() => cartItems.value.length)

  /** Selected (checked) items */
  const selectedItems = computed(() => cartItems.value.filter((item) => item.checked === 1))

  /** Selected item count */
  const selectedCount = computed(() => selectedItems.value.length)

  /** Total price of selected items */
  const selectedTotalPrice = computed(() =>
    selectedItems.value.reduce((sum, item) => sum + item.skuPrice * item.quantity, 0)
  )

  /** Whether all items are checked */
  const isAllChecked = computed(() => {
    if (cartItems.value.length === 0) return false
    return cartItems.value.every((item) => item.checked === 1)
  })

  /** Fetch cart from backend */
  async function fetchCart() {
    const res: any = await getCartList()
    cartItems.value = res.data || []
  }

  /** Add item to cart */
  async function addItem(data: { productId: number; skuId: number; quantity: number }) {
    await addCartItem(data)
    await fetchCart()
  }

  /** Update item quantity */
  async function updateQuantity(id: number, quantity: number) {
    await updateCartItem(id, { quantity })
    await fetchCart()
  }

  /** Toggle item checked status */
  async function toggleCheck(id: number, checked: boolean) {
    await updateCartItem(id, { checked: checked ? 1 : 0 })
    await fetchCart()
  }

  /** Remove items by ids */
  async function removeItems(ids: number[]) {
    await removeCartItems(ids)
    await fetchCart()
  }

  /** Toggle check-all */
  async function toggleCheckAll(checked: boolean) {
    await checkAllCartItems(checked ? 1 : 0)
    await fetchCart()
  }

  return {
    cartItems,
    cartCount,
    selectedItems,
    selectedCount,
    selectedTotalPrice,
    isAllChecked,
    fetchCart,
    addItem,
    updateQuantity,
    toggleCheck,
    removeItems,
    toggleCheckAll,
  }
})
```

- [ ] **Step 2: Commit**

```
git add src/stores/cart.ts
git commit -m "feat: add Pinia cart store with badge count and selection state"
```

---

## Task 3: CartView Page (`src/views/cart/CartView.vue`)

Full shopping cart page with product table, quantity controls, selection, and checkout bar.

**UI structure:**
1. Page title "购物车"
2. `ElTable` with columns: checkbox, product (image + name + SKU link), unit price, quantity (ElInputNumber), subtotal, action (delete button)
3. Bottom bar: select-all checkbox, selected count, total price, checkout button
4. Empty state with `ElEmpty` when no items

**Behaviors:**
- On mount, call `cartStore.fetchCart()`
- Checkbox column binds to item.checked (0/1). Changing calls `cartStore.toggleCheck(id, checked)`.
- Quantity column: ElInputNumber min=1, max=skuStock. On change call `cartStore.updateQuantity(id, value)`.
- Subtotal column: computed `item.skuPrice * item.quantity`, displayed with `formatPrice()`.
- Delete button: confirm with ElMessageBox, then `cartStore.removeItems([item.id])`.
- Select all checkbox: binds to `cartStore.isAllChecked`, on change `cartStore.toggleCheckAll(val)`.
- Bottom bar shows selected count and total price from store computed.
- Checkout button: disabled when `selectedCount === 0`. Navigates to `/order/checkout`.
- Product image uses `resolveImageUrl(item.productImage)`. Product name links to `/products/${item.productId}`.

- [ ] **Step 1: Replace the stub in `frontend/src/views/cart/CartView.vue`**

```vue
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
```

- [ ] **Step 2: Commit**

```
git add src/views/cart/CartView.vue
git commit -m "feat: implement cart page with table, quantity controls, and checkout bar"
```

---

## Task 4: CheckoutView Page (`src/views/order/CheckoutView.vue`)

Checkout page: review selected items, choose address, add remark, submit order, auto-pay with MOCK, show success.

**Flow:**
1. On mount, fetch selected cart items from store. If none, redirect to `/cart`.
2. Fetch user addresses. Show radio group for address selection.
3. Show selected cart items in a read-only summary table.
4. Remark input (textarea).
5. Submit button: `POST /api/orders` with cartItemIds, addressId, remark.
6. After order created, immediately call `POST /api/payment` with `{orderId, paymentMethod: "MOCK"}`.
7. Show ElMessageBox.success with order number and "View Order" / "Continue Shopping" buttons.
8. Redirect to order detail page.

**Guard:** If user navigates here without selected items, redirect to cart.

- [ ] **Step 1: Replace the stub in `frontend/src/views/order/CheckoutView.vue`**

```vue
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
```

- [ ] **Step 2: Commit**

```
git add src/views/order/CheckoutView.vue
git commit -m "feat: implement checkout page with address selection and mock payment"
```

---

## Task 5: OrderListView Page (`src/views/order/OrderListView.vue`)

Order list with tab-based status filtering, order cards, and pagination.

**UI structure:**
1. Page title "我的订单"
2. `ElTabs` for status filter: tabs for All, 待支付(0), 已支付(1), 待发货(2), 已发货(3), 已完成(4), 已取消(5). The "All" tab passes no status param.
3. Order cards below tabs. Each card shows: order number, create time, total amount, status tag, action buttons.
4. Action buttons per status:
   - 待支付(0): "去支付" (primary), "取消" (danger)
   - 待发货(2): "取消" (danger)
   - 已发货(3): "确认收货" (primary)
   - Others: "查看详情" (default)
5. "查看详情" is always shown as a secondary link.
6. Pagination at bottom.

**Behaviors:**
- On tab change, reset page to 1 and reload orders.
- "去支付" calls mock payment and reloads list.
- "取消" confirms with ElMessageBox then calls cancelOrder and reloads.
- "确认收货" confirms then calls completeOrder and reloads.
- Clicking order card navigates to detail.

- [ ] **Step 1: Replace the stub in `frontend/src/views/order/OrderListView.vue`**

```vue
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
```

- [ ] **Step 2: Commit**

```
git add src/views/order/OrderListView.vue
git commit -m "feat: implement order list page with status tabs and action buttons"
```

---

## Task 6: OrderDetailView Page (`src/views/order/OrderDetailView.vue`)

Order detail: order info, address snapshot, order items table, and context-sensitive action buttons.

**UI structure:**
1. Page title with back button
2. Order info section (order number, status tag, create time, pay time, total amount)
3. Address snapshot section (parse from `order.addressSnapshot` — assume JSON with fields: receiverName, phone, province, city, district, detail)
4. Order items table (product image, name, SKU, unit price, quantity, subtotal)
5. Remark display (if present)
6. Action buttons at bottom based on status (same logic as OrderListView: Pay/Cancel/ConfirmReceipt)

**Behaviors:**
- On mount, load order detail via `GET /api/orders/{id}` using route param `id`.
- Address snapshot is stored as a JSON string or object on the backend. Parse with `JSON.parse` if string, otherwise use directly. Handle null/missing gracefully.

- [ ] **Step 1: Replace the stub in `frontend/src/views/order/OrderDetailView.vue`**

```vue
<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft } from '@element-plus/icons-vue'
import { getOrderDetail, createPayment, cancelOrder, completeOrder } from '@/api/order'
import type { OrderDetailVO } from '@/types/api'
import { formatPrice, formatDateTime, getOrderStatusText, getOrderStatusColor } from '@/utils/format'
import { resolveImageUrl, PLACEHOLDER_IMAGE } from '@/utils/image'

const route = useRoute()
const router = useRouter()

const orderId = Number(route.params.id)
const order = ref<OrderDetailVO | null>(null)
const loading = ref(false)

/** Parse address snapshot (may be string or object) */
function parseAddressSnapshot(snapshot: any): { receiverName: string; phone: string; province: string; city: string; district: string; detail: string } | null {
  if (!snapshot) return null
  try {
    const addr = typeof snapshot === 'string' ? JSON.parse(snapshot) : snapshot
    return addr || null
  } catch {
    return null
  }
}

/** Format full address */
function formatAddress(addr: any): string {
  if (!addr) return '-'
  return `${addr.province || ''}${addr.city || ''}${addr.district || ''} ${addr.detail || ''}`.trim()
}

/** Load order detail */
async function loadDetail() {
  loading.value = true
  try {
    const res: any = await getOrderDetail(orderId)
    order.value = res.data
  } catch {
    ElMessage.error('获取订单详情失败')
  } finally {
    loading.value = false
  }
}

/** Go back */
function goBack() {
  router.push('/orders')
}

/** Pay order (MOCK) */
async function handlePay() {
  if (!order.value) return
  try {
    await createPayment({ orderId: order.value.id, paymentMethod: 'MOCK' })
    ElMessage.success('支付成功')
    await loadDetail()
  } catch (err: any) {
    ElMessage.error(err.message || '支付失败')
  }
}

/** Cancel order */
async function handleCancel() {
  if (!order.value) return
  try {
    await ElMessageBox.confirm('确定要取消该订单吗？', '提示', { type: 'warning' })
    await cancelOrder(order.value.id)
    ElMessage.success('订单已取消')
    await loadDetail()
  } catch {
    // cancelled or error
  }
}

/** Complete order */
async function handleComplete() {
  if (!order.value) return
  try {
    await ElMessageBox.confirm('确认已收到商品？', '提示', { type: 'info' })
    await completeOrder(order.value.id)
    ElMessage.success('已确认收货')
    await loadDetail()
  } catch {
    // cancelled or error
  }
}

onMounted(() => {
  loadDetail()
})
</script>

<template>
  <div class="order-detail-page" v-loading="loading">
    <!-- Header -->
    <div class="page-header">
      <el-button text :icon="ArrowLeft" @click="goBack">返回订单列表</el-button>
    </div>

    <template v-if="order">
      <!-- Order info -->
      <div class="section">
        <h3 class="section-title">订单信息</h3>
        <div class="info-grid">
          <div class="info-item">
            <span class="info-label">订单号：</span>
            <span class="info-value">{{ order.orderNo }}</span>
          </div>
          <div class="info-item">
            <span class="info-label">订单状态：</span>
            <el-tag :type="getOrderStatusColor(order.status) as any">
              {{ getOrderStatusText(order.status) }}
            </el-tag>
          </div>
          <div class="info-item">
            <span class="info-label">下单时间：</span>
            <span class="info-value">{{ formatDateTime(order.createTime) }}</span>
          </div>
          <div class="info-item" v-if="order.payTime">
            <span class="info-label">支付时间：</span>
            <span class="info-value">{{ formatDateTime(order.payTime) }}</span>
          </div>
          <div class="info-item" v-if="order.payMethod">
            <span class="info-label">支付方式：</span>
            <span class="info-value">{{ order.payMethod }}</span>
          </div>
          <div class="info-item" v-if="order.shippingTime">
            <span class="info-label">发货时间：</span>
            <span class="info-value">{{ formatDateTime(order.shippingTime) }}</span>
          </div>
          <div class="info-item" v-if="order.finishTime">
            <span class="info-label">完成时间：</span>
            <span class="info-value">{{ formatDateTime(order.finishTime) }}</span>
          </div>
          <div class="info-item">
            <span class="info-label">订单总额：</span>
            <span class="total-price">{{ formatPrice(order.totalAmount) }}</span>
          </div>
        </div>
      </div>

      <!-- Address -->
      <div class="section" v-if="parseAddressSnapshot(order.addressSnapshot)">
        <h3 class="section-title">收货地址</h3>
        <div class="address-info">
          <div class="address-row">
            <strong>{{ parseAddressSnapshot(order.addressSnapshot)?.receiverName }}</strong>
            <span>{{ parseAddressSnapshot(order.addressSnapshot)?.phone }}</span>
          </div>
          <div class="address-text">{{ formatAddress(parseAddressSnapshot(order.addressSnapshot)) }}</div>
        </div>
      </div>

      <!-- Order items -->
      <div class="section">
        <h3 class="section-title">商品明细</h3>
        <el-table :data="order.orderItems" style="width: 100%">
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
              {{ formatPrice(row.unitPrice) }}
            </template>
          </el-table-column>
          <el-table-column label="数量" width="80" align="center">
            <template #default="{ row }">
              {{ row.quantity }}
            </template>
          </el-table-column>
          <el-table-column label="小计" width="120" align="center">
            <template #default="{ row }">
              <span class="subtotal">{{ formatPrice(row.totalPrice) }}</span>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <!-- Remark -->
      <div class="section" v-if="order.remark">
        <h3 class="section-title">订单备注</h3>
        <p class="remark-text">{{ order.remark }}</p>
      </div>

      <!-- Actions -->
      <div class="actions-bar">
        <!-- 待支付 -->
        <template v-if="order.status === 0">
          <el-button type="primary" size="large" @click="handlePay">去支付</el-button>
          <el-button type="danger" size="large" plain @click="handleCancel">取消订单</el-button>
        </template>
        <!-- 待发货 -->
        <template v-else-if="order.status === 2">
          <el-button type="danger" size="large" plain @click="handleCancel">取消订单</el-button>
        </template>
        <!-- 已发货 -->
        <template v-else-if="order.status === 3">
          <el-button type="primary" size="large" @click="handleComplete">确认收货</el-button>
        </template>
      </div>
    </template>
  </div>
</template>

<style scoped>
.order-detail-page {
  padding: 0;
}

.page-header {
  margin-bottom: 16px;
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
  padding-bottom: 12px;
  border-bottom: 1px solid #f0f0f0;
}

/* Info grid */
.info-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 12px;
}

.info-item {
  display: flex;
  align-items: center;
  gap: 8px;
}

.info-label {
  color: #909399;
  font-size: 14px;
  flex-shrink: 0;
}

.info-value {
  color: #303133;
  font-size: 14px;
}

.total-price {
  color: #f56c6c;
  font-size: 18px;
  font-weight: 700;
}

/* Address */
.address-info {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.address-row {
  display: flex;
  gap: 12px;
  font-size: 14px;
  color: #303133;
}

.address-text {
  font-size: 14px;
  color: #606266;
}

/* Product */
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
}

.sku-name {
  font-size: 12px;
  color: #909399;
}

.subtotal {
  color: #f56c6c;
  font-weight: 600;
}

/* Remark */
.remark-text {
  font-size: 14px;
  color: #606266;
  line-height: 1.6;
}

/* Actions */
.actions-bar {
  display: flex;
  gap: 12px;
  justify-content: flex-end;
  padding: 16px 0;
}
</style>
```

- [ ] **Step 2: Commit**

```
git add src/views/order/OrderDetailView.vue
git commit -m "feat: implement order detail page with items table and status actions"
```

---

## Task 7: Update DefaultLayout Header — Cart Badge

Add the cart badge count from the Pinia cart store next to the "购物车" button in the header.

**Changes to `src/layouts/DefaultLayout.vue`:**

1. Import `useCartStore`.
2. Initialize the store and call `fetchCart()` on mount (only if logged in).
3. Replace the plain "购物车" button with an `el-badge` wrapping the button, using `cartCount` as the badge value.

**The cart link currently at line 83:**
```html
<el-button text @click="goCart">购物车</el-button>
```

**Becomes:**
```html
<el-badge :value="cartCount" :hidden="cartCount === 0" class="badge-item">
  <el-button text @click="goCart">购物车</el-button>
</el-badge>
```

- [ ] **Step 1: Update `frontend/src/layouts/DefaultLayout.vue`**

In the `<script setup>` section, add the cart store import and initialization:

Find this line:
```typescript
import { useUserStore } from '@/stores/user'
```

Add after it:
```typescript
import { useCartStore } from '@/stores/cart'
import { onMounted, watch } from 'vue'
```

Find this line:
```typescript
const userStore = useUserStore()
```

Add after it:
```typescript
const cartStore = useCartStore()
const cartCount = ref(0)
```

Add the `onMounted` and `watch` logic (after `unreadCount` ref, before the first function):

Find:
```typescript
const unreadCount = ref(0) // Phase 4 中实现 WebSocket 后更新
```

Add after it:
```typescript

/** Load cart count on login, clear on logout */
onMounted(async () => {
  if (userStore.isLoggedIn) {
    await cartStore.fetchCart()
    cartCount.value = cartStore.cartCount
  }
})

watch(() => userStore.isLoggedIn, async (loggedIn) => {
  if (loggedIn) {
    await cartStore.fetchCart()
    cartCount.value = cartStore.cartCount
  } else {
    cartCount.value = 0
  }
})

watch(() => cartStore.cartCount, (val) => {
  cartCount.value = val
})
```

Also ensure `ref` and `watch` are imported — check the existing import line:
```typescript
import { ref, computed } from 'vue'
```
Change it to:
```typescript
import { ref, computed, onMounted, watch } from 'vue'
```

In the `<template>` section, find:
```html
<el-button text @click="goCart">购物车</el-button>
```

Replace it with:
```html
<el-badge :value="cartCount" :hidden="cartCount === 0" class="badge-item">
  <el-button text @click="goCart">购物车</el-button>
</el-badge>
```

The complete updated `DefaultLayout.vue` should look like this:

```vue
<script setup lang="ts">
import { ref, computed, onMounted, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { useCartStore } from '@/stores/cart'
import { Search } from '@element-plus/icons-vue'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const cartStore = useCartStore()

const searchKeyword = ref('')

const isLoggedIn = computed(() => userStore.isLoggedIn)
const isAdmin = computed(() => userStore.isAdmin)
const displayName = computed(() => userStore.username)
const unreadCount = ref(0) // Phase 4 中实现 WebSocket 后更新
const cartCount = ref(0)

/** Load cart count on login, clear on logout */
onMounted(async () => {
  if (userStore.isLoggedIn) {
    await cartStore.fetchCart()
    cartCount.value = cartStore.cartCount
  }
})

watch(() => userStore.isLoggedIn, async (loggedIn) => {
  if (loggedIn) {
    await cartStore.fetchCart()
    cartCount.value = cartStore.cartCount
  } else {
    cartCount.value = 0
  }
})

watch(() => cartStore.cartCount, (val) => {
  cartCount.value = val
})

function handleSearch() {
  if (searchKeyword.value.trim()) {
    router.push({ path: '/search', query: { keyword: searchKeyword.value.trim() } })
  }
}

function goLogin() {
  router.push('/login')
}

function goProfile() {
  router.push('/user/profile')
}

function goCart() {
  router.push('/cart')
}

function goOrders() {
  router.push('/orders')
}

function goAdmin() {
  router.push('/admin')
}

function goNotifications() {
  router.push('/notifications')
}

function handleLogout() {
  userStore.logout()
  router.push('/')
}

function goSeckill() {
  router.push('/seckill')
}
</script>

<template>
  <div class="default-layout">
    <!-- 顶部导航 -->
    <el-header class="header">
      <div class="header-content">
        <div class="logo" @click="router.push('/')">
          B2C 商城
        </div>

        <div class="search-bar">
          <el-input
            v-model="searchKeyword"
            placeholder="搜索商品..."
            :prefix-icon="Search"
            clearable
            @keyup.enter="handleSearch"
            size="large"
          />
        </div>

        <div class="header-actions">
          <template v-if="isLoggedIn">
            <el-badge :value="unreadCount" :hidden="unreadCount === 0" class="badge-item">
              <el-button text @click="goNotifications">消息</el-button>
            </el-badge>
            <el-badge :value="cartCount" :hidden="cartCount === 0" class="badge-item">
              <el-button text @click="goCart">购物车</el-button>
            </el-badge>
            <el-button text @click="goOrders">我的订单</el-button>
            <el-button text @click="goSeckill">秒杀</el-button>
            <el-dropdown @command="handleLogout">
              <span class="user-name">{{ displayName }} ▾</span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item @click="goProfile">个人中心</el-dropdown-item>
                  <el-dropdown-item v-if="isAdmin" @click="goAdmin">管理后台</el-dropdown-item>
                  <el-dropdown-item divided @click="handleLogout">退出登录</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <template v-else>
            <el-button type="primary" @click="goLogin">登录 / 注册</el-button>
          </template>
        </div>
      </div>
    </el-header>

    <!-- 主内容区 -->
    <el-main class="main-content">
      <router-view />
    </el-main>

    <!-- 底部 -->
    <el-footer class="footer">
      <p>B2C 电商平台 &copy; 2026 — 基于 Vue 3 + Spring Boot 3</p>
    </el-footer>
  </div>
</template>

<style scoped>
.default-layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
}

.header {
  background: #fff;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.08);
  position: sticky;
  top: 0;
  z-index: 100;
  height: 60px;
}

.header-content {
  max-width: 1200px;
  margin: 0 auto;
  display: flex;
  align-items: center;
  height: 100%;
  gap: 24px;
  padding: 0 20px;
}

.logo {
  font-size: 20px;
  font-weight: 700;
  color: #409eff;
  cursor: pointer;
  white-space: nowrap;
}

.search-bar {
  flex: 1;
  max-width: 480px;
}

.header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  white-space: nowrap;
}

.badge-item {
  margin-right: 8px;
}

.user-name {
  cursor: pointer;
  font-size: 14px;
}

.main-content {
  flex: 1;
  padding: 20px;
  max-width: 1200px;
  width: 100%;
  margin: 0 auto;
  box-sizing: border-box;
}

.footer {
  background: #f5f5f5;
  text-align: center;
  color: #999;
  font-size: 13px;
  height: 60px;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
```

- [ ] **Step 2: Commit**

```
git add src/layouts/DefaultLayout.vue
git commit -m "feat: add cart badge count to header from Pinia cart store"
```

---

## Summary

After all tasks are complete, the following files will be created or modified:

| File | Action | Purpose |
|------|--------|---------|
| `src/api/cart.ts` | Create | Cart CRUD API functions |
| `src/api/order.ts` | Create | Order and payment API functions |
| `src/api/address.ts` | Create | User address API functions |
| `src/stores/cart.ts` | Create | Pinia cart store with badge count |
| `src/views/cart/CartView.vue` | Modify | Full cart page with table and checkout |
| `src/views/order/CheckoutView.vue` | Modify | Checkout with address and mock payment |
| `src/views/order/OrderListView.vue` | Modify | Order list with status tabs |
| `src/views/order/OrderDetailView.vue` | Modify | Order detail with items and actions |
| `src/layouts/DefaultLayout.vue` | Modify | Cart badge in header |

**Complete user flow:**
1. User adds items to cart (from ProductDetailView — Phase 2 integration, calls `cartStore.addItem()`)
2. User visits `/cart` → sees cart with all items, selects some, clicks "去结算"
3. User visits `/order/checkout` → selects address, reviews items, submits order
4. Order created → auto MOCK payment → success dialog → view order or continue shopping
5. User visits `/orders` → sees order list filtered by status, can pay/cancel/confirm
6. User visits `/orders/:id` → sees full order detail with items and actions
