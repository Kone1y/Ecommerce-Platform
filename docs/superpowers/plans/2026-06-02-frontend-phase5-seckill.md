# Frontend Phase 5: Seckill (Flash Sale) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement the user-facing seckill (flash sale) module: a seckill listing page with countdown timers, stock progress bars, and a complete seckill execution flow (click -> queue -> poll result -> redirect to order).

**Architecture:** Single-page SeckillView under DefaultLayout. Reusable CountdownTimer component for live HH:MM:SS display. Seckill API layer wraps the three backend endpoints. The execution flow uses POST to initiate, then polls GET /result every 2 seconds until a final status (success/failure) is returned. Product name/image are fetched per seckill item via GET /api/products/{productId}.

**Tech Stack:** Vue 3.5 + TypeScript 5 + Element Plus 2.9 + Vue Router 4 + Pinia 2 + Axios 1.7

**Project Root:** `D:\AppCode\langchain\ecommerce-platform`
**Frontend Root:** `D:/AppCode/langchain/ecommerce-platform/frontend`
**Base URL (dev):** `http://localhost:8080`

**Prerequisites:** Phases 1-4 complete. `request.ts`, `format.ts`, `types/api.ts`, `DefaultLayout.vue`, `useUserStore`, router (with `/seckill` route) all exist. Seckill placeholder view exists at `src/views/seckill/SeckillView.vue`.

---

## Backend API Reference

| Method | Path | Auth | Response |
|--------|------|------|----------|
| GET | `/api/seckill/list` | No | `Result<List<Map>>` — array of: `id, productId, skuId, seckillPrice, totalStock, availableStock, startTime, endTime, status` |
| POST | `/api/seckill/{seckillProductId}` | Yes | `Result<String>` — `"排队中，正在处理订单..."` |
| GET | `/api/seckill/result/{seckillProductId}` | Yes | `Result<SeckillResultVO>` — `{seckillOrderId, orderId, status, statusDesc}` where status: 0=排队中, 1=成功, 2=失败 |
| GET | `/api/products/{id}` | No | `Result<ProductDetail>` — used to get product name and image for display |

**Seckill status mapping:**
| status | meaning | UI behavior |
|--------|---------|------------|
| 0 | Not started | Countdown shows "距开始还有", button disabled |
| 1 | Active | Countdown shows "距结束还有", button enabled |
| 2 | Ended | Button disabled, shows "已结束" |

---

## File Structure

```
ecommerce-platform/
  frontend/src/
    api/
      seckill.ts                        (new) — seckill API functions
      product.ts                        (verify exists from Phase 2, may need getProductDetail)
    components/
      CountdownTimer.vue                 (new) — reusable countdown component
    views/
      seckill/
        SeckillView.vue                  (replace placeholder) — seckill listing page
  docs/superpowers/plans/
    2026-06-02-frontend-phase5-seckill.md (this file)
```

---

### Task 1: Seckill API Layer

**Files:**
- Create: `frontend/src/api/seckill.ts`
- Verify/Update: `frontend/src/api/product.ts` (ensure `getProductDetail` exists)

- [ ] **Step 1: Create `frontend/src/api/seckill.ts`**

```typescript
import request from './request'
import type { Result, SeckillProduct, SeckillResultVO } from '@/types/api'

/** 秒杀列表项（后端返回 Map 格式） */
export interface SeckillListItem {
  id: number
  productId: number
  skuId: number
  seckillPrice: number
  totalStock: number
  availableStock: number
  startTime: string
  endTime: string
  status: number
}

/** 获取秒杀商品列表（公开接口） */
export function getSeckillList(): Promise<Result<SeckillListItem[]>> {
  return request.get('/api/seckill/list')
}

/** 执行秒杀（需登录） */
export function executeSeckill(seckillProductId: number): Promise<Result<string>> {
  return request.post(`/api/seckill/${seckillProductId}`)
}

/** 查询秒杀结果（需登录） */
export function getSeckillResult(seckillProductId: number): Promise<Result<SeckillResultVO>> {
  return request.get(`/api/seckill/result/${seckillProductId}`)
}
```

- [ ] **Step 2: Verify `frontend/src/api/product.ts` has `getProductDetail`**

Check if `product.ts` already has a function to fetch product detail by ID. If it does not exist (Phase 2 may not have been fully implemented yet), create it:

```typescript
// If product.ts does not exist, create it:
import request from './request'
import type { Result, ProductDetail } from '@/types/api'

/** 获取商品详情 */
export function getProductDetail(id: number): Promise<Result<ProductDetail>> {
  return request.get(`/api/products/${id}`)
}
```

If `product.ts` already exists and has `getProductDetail`, skip this step. If it exists but lacks `getProductDetail`, add the function.

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/api/seckill.ts frontend/src/api/product.ts
git commit -m "feat(frontend): add seckill API layer and verify product detail API"
```

---

### Task 2: CountdownTimer Component

**Files:**
- Create: `frontend/src/components/CountdownTimer.vue`

- [ ] **Step 1: Create `frontend/src/components/CountdownTimer.vue`**

```vue
<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted } from 'vue'

const props = withDefaults(defineProps<{
  /** Target datetime string (ISO or parseable format) */
  endTime: string
  /** Start datetime string — if provided, shows "not started" state before this time */
  startTime?: string
  /** Whether the seckill is active (status=1) */
  isActive: boolean
}>(), {
  startTime: undefined,
})

const emit = defineEmits<{
  (e: 'expired'): void
  (e: 'started'): void
}>()

const now = ref(Date.now())
let timer: ReturnType<typeof setInterval> | null = null

const targetTime = computed(() => new Date(props.endTime).getTime())
const startTimeMs = computed(() => props.startTime ? new Date(props.startTime).getTime() : 0)

const remainingMs = computed(() => {
  return Math.max(0, targetTime.value - now.value)
})

const isNotStarted = computed(() => {
  return props.startTime && now.value < startTimeMs.value
})

const beforeStartMs = computed(() => {
  return props.startTime ? Math.max(0, startTimeMs.value - now.value) : 0
})

const hours = computed(() => {
  const ms = isNotStarted.value ? beforeStartMs.value : remainingMs.value
  return Math.floor(ms / 3600000).toString().padStart(2, '0')
})

const minutes = computed(() => {
  const ms = isNotStarted.value ? beforeStartMs.value : remainingMs.value
  return Math.floor((ms % 3600000) / 60000).toString().padStart(2, '0')
})

const seconds = computed(() => {
  const ms = isNotStarted.value ? beforeStartMs.value : remainingMs.value
  return Math.floor((ms % 60000) / 1000).toString().padStart(2, '0')
})

const isExpired = computed(() => remainingMs.value <= 0 && !isNotStarted.value)

const statusText = computed(() => {
  if (isExpired.value) return '已结束'
  if (isNotStarted.value) return '距开始还有'
  return '距结束还有'
})

onMounted(() => {
  timer = setInterval(() => {
    now.value = Date.now()

    // Emit 'started' when the start time is reached
    if (isNotStarted.value && props.startTime && Date.now() >= startTimeMs.value) {
      emit('started')
    }

    // Emit 'expired' when countdown reaches zero
    if (remainingMs.value <= 0 && !isExpired.value) {
      emit('expired')
    }
  }, 1000)
})

onUnmounted(() => {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
})
</script>

<template>
  <div class="countdown-timer">
    <span class="status-text">{{ statusText }}</span>
    <div v-if="!isExpired" class="time-blocks">
      <span class="time-block">{{ hours }}</span>
      <span class="separator">:</span>
      <span class="time-block">{{ minutes }}</span>
      <span class="separator">:</span>
      <span class="time-block">{{ seconds }}</span>
    </div>
    <span v-else class="expired-text">活动已结束</span>
  </div>
</template>

<style scoped>
.countdown-timer {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
}

.status-text {
  color: #666;
}

.time-blocks {
  display: inline-flex;
  align-items: center;
}

.time-block {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 24px;
  height: 24px;
  padding: 0 4px;
  background: #333;
  color: #fff;
  border-radius: 3px;
  font-size: 13px;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}

.separator {
  color: #333;
  font-weight: 700;
}

.expired-text {
  color: #999;
  font-size: 13px;
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/components/CountdownTimer.vue
git commit -m "feat(frontend): add reusable CountdownTimer component with auto-update"
```

---

### Task 3: SeckillView — Seckill Listing Page

**Files:**
- Replace: `frontend/src/views/seckill/SeckillView.vue` (currently a placeholder)

This is the main seckill page. It fetches the seckill list, enriches each item with product name/image from `/api/products/{productId}`, and renders a card grid.

- [ ] **Step 1: Replace `frontend/src/views/seckill/SeckillView.vue`**

```vue
<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getSeckillList, executeSeckill, getSeckillResult } from '@/api/seckill'
import { getProductDetail } from '@/api/product'
import type { SeckillListItem, SeckillResultVO, ProductDetail } from '@/types/api'
import { formatPrice } from '@/utils/format'
import CountdownTimer from '@/components/CountdownTimer.vue'
import { ElMessageBox, ElMessage } from 'element-plus'
import type { Action } from 'element-plus'

const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const seckillList = ref<Array<SeckillListItem & { productName: string; productImage: string | null }>>([])
const seckillPriceMap = ref<Record<number, number>>({}) // productId -> original price

/** Load seckill list and enrich with product details */
async function loadSeckillList() {
  loading.value = true
  try {
    const res = await getSeckillList()
    const list: SeckillListItem[] = res.data

    // Fetch product details for each seckill item in parallel
    const enriched = await Promise.all(
      list.map(async (item) => {
        let productName = '商品加载中...'
        let productImage: string | null = null
        try {
          const productRes: any = await getProductDetail(item.productId)
          const product: ProductDetail = productRes.data
          productName = product.name
          productImage = product.mainImage
          seckillPriceMap.value[item.productId] = product.price
        } catch {
          // Product fetch failed, keep placeholder
        }
        return { ...item, productName, productImage }
      })
    )

    seckillList.value = enriched
  } catch (e) {
    // Error already handled by Axios interceptor
  } finally {
    loading.value = false
  }
}

/** Whether the seckill button should be enabled */
function isButtonEnabled(item: SeckillListItem): boolean {
  if (!userStore.isLoggedIn) return false
  if (item.status !== 1) return false
  if (new Date(item.startTime) > new Date()) return false
  if (new Date(item.endTime) < new Date()) return false
  return true
}

/** Compute stock percentage for progress bar */
function stockPercent(item: SeckillListItem): number {
  if (item.totalStock === 0) return 0
  return Math.round((item.availableStock / item.totalStock) * 100)
}

/** Progress bar color based on remaining stock */
function stockColor(item: SeckillListItem): string {
  const pct = stockPercent(item)
  if (pct > 50) return '#67c23a' // green
  if (pct > 20) return '#e6a23c' // orange
  return '#f56c6c' // red
}

/** Button text for the seckill action */
function buttonText(item: SeckillListItem): string {
  if (!userStore.isLoggedIn) return '请先登录'
  if (new Date(item.endTime) < new Date() || item.status === 2) return '已结束'
  if (new Date(item.startTime) > new Date() || item.status === 0) return '未开始'
  if (item.availableStock <= 0) return '已抢光'
  return '立即抢购'
}

/** Handle seckill countdown expired */
function handleExpired(_id: number) {
  // Reload list to reflect updated status
  loadSeckillList()
}

/** Execute seckill purchase */
async function handleSeckill(item: SeckillListItem) {
  if (!userStore.isLoggedIn) {
    ElMessage.warning('请先登录后再参与秒杀')
    router.push('/login')
    return
  }

  if (!isButtonEnabled(item)) return

  try {
    // Step 1: Execute seckill
    const res = await executeSeckill(item.id)
    const message = res.data || '排队中，正在处理订单...'

    ElMessageBox.alert(message, '秒杀提交', {
      confirmButtonText: '查看结果',
      showCancelButton: false,
      closeOnClickModal: false,
      closeOnPressEscape: false,
    })

    // Step 2: Poll for result
    pollSeckillResult(item.id)
  } catch (e: any) {
    // Errors like "已参与", "已抢光" are shown by Axios interceptor
  }
}

/** Poll seckill result every 2 seconds */
async function pollSeckillResult(seckillProductId: number) {
  const maxAttempts = 60 // Maximum 120 seconds of polling
  let attempts = 0

  const poll = async () => {
    attempts++
    if (attempts > maxAttempts) {
      ElMessage.warning('查询超时，请在订单列表中查看')
      return
    }

    try {
      const res: any = await getSeckillResult(seckillProductId)
      const result: SeckillResultVO | null = res.data

      if (!result) {
        // No seckill order record found — something went wrong
        ElMessageBox.close()
        ElMessage.error('秒杀异常，请稍后重试')
        return
      }

      if (result.status === 0) {
        // Still pending — poll again in 2 seconds
        setTimeout(poll, 2000)
        return
      }

      // Final result received — close the "排队中" dialog and show result
      ElMessageBox.close()

      if (result.status === 1 && result.orderId) {
        // Success — offer to view order
        ElMessageBox.alert(
          '恭喜！秒杀成功，订单已创建。',
          '秒杀成功',
          {
            confirmButtonText: '查看订单',
            type: 'success',
          }
        ).then(() => {
          router.push(`/orders/${result.orderId}`)
        }).catch(() => {
          // User closed dialog
        })
      } else {
        // Failed
        ElMessageBox.alert(
          result.statusDesc || '秒杀失败，请下次再试',
          '秒杀结果',
          {
            confirmButtonText: '我知道了',
            type: 'error',
          }
        )
      }

      // Reload the list to refresh stock numbers
      loadSeckillList()
    } catch (e) {
      // Network error during polling — retry
      setTimeout(poll, 2000)
    }
  }

  // Start polling after a short delay
  setTimeout(poll, 2000)
}

/** Get original price from product detail fetch */
function getOriginalPrice(item: SeckillListItem): number {
  return seckillPriceMap.value[item.productId] || item.seckillPrice
}

onMounted(() => {
  loadSeckillList()
})
</script>

<template>
  <div class="seckill-page">
    <div class="seckill-header">
      <h1 class="seckill-title">限时秒杀</h1>
      <p class="seckill-subtitle">超值低价，限量抢购，手慢无！</p>
    </div>

    <div v-loading="loading" class="seckill-list">
      <el-empty v-if="!loading && seckillList.length === 0" description="暂无进行中的秒杀活动" />

      <div v-else class="seckill-grid">
        <div
          v-for="item in seckillList"
          :key="item.id"
          class="seckill-card"
        >
          <!-- Product image -->
          <div class="card-image">
            <el-image
              :src="item.productImage || 'https://via.placeholder.com/280x280?text=No+Image'"
              fit="cover"
              class="product-img"
            >
              <template #error>
                <div class="image-error">
                  <el-icon :size="40" color="#ccc"><Picture /></el-icon>
                </div>
              </template>
            </el-image>
          </div>

          <!-- Product info -->
          <div class="card-info">
            <h3 class="product-name" :title="item.productName">{{ item.productName }}</h3>

            <div class="price-row">
              <span class="seckill-price">{{ formatPrice(item.seckillPrice) }}</span>
              <span class="original-price">{{ formatPrice(getOriginalPrice(item)) }}</span>
            </div>

            <!-- Stock progress -->
            <div class="stock-row">
              <el-progress
                :percentage="stockPercent(item)"
                :stroke-width="8"
                :color="stockColor(item)"
                :show-text="false"
              />
              <span class="stock-text">
                已抢 {{ item.totalStock - item.availableStock }} / {{ item.totalStock }}
              </span>
            </div>

            <!-- Countdown timer -->
            <div class="countdown-row">
              <CountdownTimer
                :end-time="item.endTime"
                :start-time="item.startTime"
                :is-active="item.status === 1"
                @expired="handleExpired(item.id)"
              />
            </div>

            <!-- Action button -->
            <div class="action-row">
              <el-button
                type="danger"
                size="large"
                :disabled="!isButtonEnabled(item)"
                class="seckill-btn"
                @click="handleSeckill(item)"
              >
                {{ buttonText(item) }}
              </el-button>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.seckill-page {
  min-height: 100%;
}

.seckill-header {
  text-align: center;
  padding: 32px 0 24px;
  border-bottom: 2px solid #f5222d;
  margin-bottom: 24px;
}

.seckill-title {
  font-size: 28px;
  font-weight: 700;
  color: #f5222d;
  margin: 0 0 8px;
}

.seckill-subtitle {
  font-size: 14px;
  color: #999;
  margin: 0;
}

.seckill-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 20px;
}

.seckill-card {
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
  box-shadow: 0 2px 12px rgba(0, 0, 0, 0.08);
  transition: transform 0.2s, box-shadow 0.2s;
}

.seckill-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.12);
}

.card-image {
  width: 100%;
  aspect-ratio: 1 / 1;
  overflow: hidden;
  background: #f5f5f5;
}

.product-img {
  width: 100%;
  height: 100%;
}

.image-error {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  height: 100%;
  background: #f9f9f9;
}

.card-info {
  padding: 16px;
}

.product-name {
  font-size: 14px;
  font-weight: 500;
  color: #333;
  margin: 0 0 8px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.price-row {
  display: flex;
  align-items: baseline;
  gap: 8px;
  margin-bottom: 10px;
}

.seckill-price {
  font-size: 22px;
  font-weight: 700;
  color: #f5222d;
}

.original-price {
  font-size: 13px;
  color: #bbb;
  text-decoration: line-through;
}

.stock-row {
  margin-bottom: 10px;
}

.stock-text {
  display: block;
  font-size: 12px;
  color: #999;
  margin-top: 4px;
}

.countdown-row {
  margin-bottom: 12px;
}

.action-row {
  width: 100%;
}

.seckill-btn {
  width: 100%;
  font-size: 15px;
  font-weight: 700;
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/seckill/SeckillView.vue
git commit -m "feat(frontend): add seckill listing page with countdown timers, stock progress, and purchase flow"
```

---

### Task 4: Verify DefaultLayout Navigation Entry

The "秒杀" link in the header navigation was already added in Phase 1's DefaultLayout. This task verifies it is present and correctly wired.

- [ ] **Step 1: Verify DefaultLayout has seckill navigation**

Check that `frontend/src/layouts/DefaultLayout.vue` contains the seckill navigation link. From the Phase 1 plan, the DefaultLayout already includes:

```vue
<el-button text @click="goSeckill">秒杀</el-button>
```

And the function:
```typescript
function goSeckill() {
  router.push('/seckill')
}
```

If these are missing, add them. If they exist, no changes needed.

- [ ] **Step 2: Verify router has `/seckill` route**

Check that `frontend/src/router/index.ts` contains the seckill route (from Phase 1 plan, it already does):

```typescript
{
  path: 'seckill',
  name: 'Seckill',
  component: () => import('@/views/seckill/SeckillView.vue'),
  meta: { title: '秒杀专区', public: true },
},
```

If missing, add it. If it exists, no changes needed.

- [ ] **Step 3: No commit needed if nothing changed**

---

### Task 5: Final Verification and Integration Test

- [ ] **Step 1: Start the development server**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend
npm run dev
```

- [ ] **Step 2: Navigate to seckill page**

Open `http://localhost:5173/seckill` in browser.

- [ ] **Step 3: Verify TypeScript compilation**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend
npx vue-tsc --noEmit
```

Expected: No errors.

- [ ] **Step 4: Visual and functional verification checklist**

| # | Test Case | Expected Result |
|---|-----------|-----------------|
| 1 | Navigate to `/seckill` without login | Page loads with seckill cards (if any), all "立即抢购" buttons show "请先登录" and are disabled |
| 2 | Countdown timer display | Each card shows "距开始还有" or "距结束还有" with HH:MM:SS format, auto-updates every second |
| 3 | Seckill price display | Red large text showing seckill price, original price crossed out in grey |
| 4 | Stock progress bar | Green/orange/red progress bar showing stock consumption ratio |
| 5 | Click "秒杀" link in header | Navigates to `/seckill` page |
| 6 | Login and reload | "立即抢购" buttons become enabled for active seckill items |
| 7 | Click "立即抢购" (with backend running) | Shows "排队中" ElMessageBox alert |
| 8 | Result polling (success) | After ~2s, dialog updates to show success with "查看订单" button |
| 9 | Click "查看订单" | Redirects to `/orders/{orderId}` |
| 10 | Result polling (failure) | Shows error message box with failure reason |
| 11 | Empty state | Shows "暂无进行中的秒杀活动" empty placeholder |
| 12 | Not-started seckill | Countdown shows "距开始还有", button shows "未开始" and is disabled |
| 13 | Expired seckill | Countdown shows "已结束", button shows "已结束" and is disabled |

- [ ] **Step 5: Commit all final changes**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/
git commit -m "feat(frontend): complete Phase 5 — seckill module with countdown, stock progress, and purchase flow"
```

---

## Phase 5 Completion Checklist

- [ ] `frontend/src/api/seckill.ts` — getSeckillList, executeSeckill, getSeckillResult
- [ ] `frontend/src/components/CountdownTimer.vue` — reusable countdown with setInterval/onUnmounted cleanup
- [ ] `frontend/src/views/seckill/SeckillView.vue` — full seckill listing page
- [ ] Product image/name enrichment via `/api/products/{productId}`
- [ ] Stock progress bar using ElProgress
- [ ] Seckill price in large red text, original price crossed out
- [ ] Countdown timer auto-updates every second
- [ ] "立即抢购" button disabled when not logged in, status != 1, or startTime > now
- [ ] POST -> "排队中" -> poll GET /result every 2s -> show success/failure
- [ ] ElMessageBox for result display
- [ ] Redirect to order detail on success
- [ ] DefaultLayout seckill navigation entry present and working
- [ ] TypeScript compiles without errors
- [ ] `npx vue-tsc --noEmit` passes

---

## Notes for Agent

1. **Backend dependency:** The seckill page works best with the backend running. If the backend is not running, the page will show an empty state (API calls fail gracefully).

2. **Polling strategy:** The poll uses `setTimeout` recursion (not `setInterval`) so each poll only triggers the next after the previous completes, preventing overlap.

3. **ElMessageBox.close():** After polling finishes, `ElMessageBox.close()` dismisses the original "排队中" alert before showing the final result. This requires Element Plus 2.x — `ElMessageBox.close()` is a static method that closes the topmost MessageBox.

4. **Image fallback:** If `productImage` is null or the image fails to load, a placeholder/error state is shown via the `el-image` error slot.

5. **Original price mapping:** The original price comes from `ProductDetail.price` (fetched from `/api/products/{productId}`). If the fetch fails, the seckill price is shown as both values (no crossed-out price).

6. **Component directory:** If `frontend/src/components/` directory does not yet exist, create it before writing `CountdownTimer.vue`.
