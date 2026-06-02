# Frontend Phase 4: User Center + Address Management + Notifications with WebSocket Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement user profile editing, address management (CRUD + default address), notification list with pagination and read status, and real-time WebSocket-based notification push with ElNotification popup and header badge integration.

**Architecture:** Three new view pages (ProfileView, AddressView, NotificationView) under the DefaultLayout. A reusable AddressForm component shared with the checkout flow. A WebSocket client utility managing a persistent connection to `/ws/notifications?userId={id}`. A Pinia notification store coordinating WebSocket lifecycle and unread count. Integration into DefaultLayout shows the unread badge and triggers ElNotification popups on incoming messages.

**Tech Stack:** Vue 3 + TypeScript + Element Plus + Pinia + native WebSocket API

**Project Root:** `D:\AppCode\langchain\ecommerce-platform`
**Frontend Root:** `D:/AppCode/langchain/ecommerce-platform/frontend`
**Base URL (dev):** `http://localhost:8080`

**Prerequisites:** Phase 1-3 complete. Frontend dev server running on port 5173. Backend running on port 8080.

---

## File Structure (new files only)

```
frontend/src/
  api/
    user.ts                        (new) — getUserInfo, updateUserInfo
    address.ts                     (new) — address CRUD API
    notification.ts                (new) — notification list, unread count, mark read
  utils/
    websocket.ts                   (new) — WebSocket connection manager
  stores/
    notification.ts                (new) — unread count, WebSocket lifecycle
  components/
    AddressForm.vue                (new) — reusable address form (shared with checkout)
  views/
    user/
      ProfileView.vue              (replace placeholder) — user profile page
      AddressView.vue              (replace placeholder) — address management
    notification/
      NotificationView.vue         (replace placeholder) — notification list
  types/
    api.ts                         (modify) — add UnreadCountVO, WebSocketMessage types
  layouts/
    DefaultLayout.vue              (modify) — integrate notification badge + ElNotification
  router/
    guards.ts                      (modify) — connect/disconnect WebSocket on login/logout
```

---

### Task 1: API layer -- user.ts, address.ts, notification.ts + type updates

- [ ] **Step 1: Add missing types to api.ts**

Edit `frontend/src/types/api.ts` -- append at the end:

```typescript
/** 未读通知数量 */
export interface UnreadCountVO {
  count: number
}

/** WebSocket 消息 */
export interface WebSocketMessage {
  type: string
  data: any
}

/** 通知类型颜色映射 (Element Plus tag type) */
export type NotificationTagType = '' | 'success' | 'warning' | 'info' | 'danger'
```

- [ ] **Step 2: Create user API**

Create `frontend/src/api/user.ts`:

```typescript
import request from './request'
import type { Result, User, UpdateUserRequest } from '@/types/api'

/** 获取当前用户信息 */
export function getUserInfo(): Promise<Result<User>> {
  return request.get('/api/user/info')
}

/** 更新用户信息 */
export function updateUserInfo(data: UpdateUserRequest): Promise<Result<void>> {
  return request.put('/api/user/info', data)
}
```

- [ ] **Step 3: Create address API**

Create `frontend/src/api/address.ts`:

```typescript
import request from './request'
import type { Result, UserAddress, AddressRequest } from '@/types/api'

/** 获取地址列表 */
export function getAddressList(): Promise<Result<UserAddress[]>> {
  return request.get('/api/addresses')
}

/** 获取默认地址 */
export function getDefaultAddress(): Promise<Result<UserAddress>> {
  return request.get('/api/addresses/default')
}

/** 新增地址 */
export function addAddress(data: AddressRequest): Promise<Result<number>> {
  return request.post('/api/addresses', data)
}

/** 修改地址 */
export function updateAddress(id: number, data: AddressRequest): Promise<Result<void>> {
  return request.put(`/api/addresses/${id}`, data)
}

/** 删除地址 */
export function deleteAddress(id: number): Promise<Result<void>> {
  return request.delete(`/api/addresses/${id}`)
}
```

- [ ] **Step 4: Create notification API**

Create `frontend/src/api/notification.ts`:

```typescript
import request from './request'
import type { Result, PageResult, NotificationVO, UnreadCountVO } from '@/types/api'

/** 分页查询通知列表 */
export function getNotifications(pageNum: number, pageSize: number): Promise<Result<PageResult<NotificationVO>>> {
  return request.get('/api/notifications', { params: { pageNum, pageSize } })
}

/** 获取未读通知数量 */
export function getUnreadCount(): Promise<Result<UnreadCountVO>> {
  return request.get('/api/notifications/unread-count')
}

/** 标记单条通知已读 */
export function markNotificationRead(id: number): Promise<Result<void>> {
  return request.put(`/api/notifications/${id}/read`)
}

/** 标记全部已读 */
export function markAllNotificationsRead(): Promise<Result<void>> {
  return request.put('/api/notifications/read-all')
}
```

- [ ] **Step 5: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/api/user.ts frontend/src/api/address.ts frontend/src/api/notification.ts frontend/src/types/api.ts
git commit -m "feat(frontend): add user, address, notification API modules and UnreadCountVO type"
```

---

### Task 2: WebSocket client (utils/websocket.ts)

- [ ] **Step 1: Create WebSocket connection manager**

Create `frontend/src/utils/websocket.ts`:

```typescript
/**
 * WebSocket 连接管理器
 *
 * 连接到后端 /ws/notifications?userId={id}，接收实时通知推送。
 * 断线自动重连（指数退避，最大间隔 30s）。
 */

type MessageHandler = (data: any) => void

class WebSocketClient {
  private ws: WebSocket | null = null
  private userId: number | null = null
  private url: string = ''
  private reconnectAttempts = 0
  private maxReconnectAttempts = 10
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null
  private heartbeatTimer: ReturnType<typeof setInterval> | null = null
  private messageHandlers: MessageHandler[] = []
  private _connected = false

  /** 当前是否已连接 */
  get isConnected(): boolean {
    return this._connected && this.ws?.readyState === WebSocket.OPEN
  }

  /**
   * 连接 WebSocket
   * @param userId 用户 ID
   * @param onMessage 收到消息的回调
   */
  connect(userId: number, onMessage: MessageHandler): void {
    this.disconnect() // 先断开旧连接

    this.userId = userId
    this.reconnectAttempts = 0

    // 注册消息处理器
    this.messageHandlers = [onMessage]

    // 构造 WebSocket URL
    // 开发环境: ws://localhost:8080/ws/notifications?userId=123
    // 生产环境: wss://domain/ws/notifications?userId=123 (同源)
    const wsBase = import.meta.env.VITE_WS_URL || `ws://${window.location.host}`
    this.url = `${wsBase}/ws/notifications?userId=${userId}`

    this.createConnection()
  }

  /** 注册额外的消息处理器 */
  onMessage(handler: MessageHandler): void {
    this.messageHandlers.push(handler)
  }

  /** 断开 WebSocket（不自动重连） */
  disconnect(): void {
    this.clearTimers()

    if (this.ws) {
      this._connected = false
      this.ws.onclose = null // 防止触发自动重连
      this.ws.close()
      this.ws = null
    }

    this.userId = null
    this.reconnectAttempts = 0
    this.messageHandlers = []
  }

  /** 创建 WebSocket 连接 */
  private createConnection(): void {
    if (!this.userId) return

    try {
      this.ws = new WebSocket(this.url)
    } catch (e) {
      console.error('[WebSocket] 创建连接失败:', e)
      this.scheduleReconnect()
      return
    }

    this.ws.onopen = () => {
      console.log('[WebSocket] 连接成功, userId:', this.userId)
      this._connected = true
      this.reconnectAttempts = 0
      this.startHeartbeat()
    }

    this.ws.onmessage = (event: MessageEvent) => {
      try {
        const payload = JSON.parse(event.data as string)

        // 忽略 pong 响应
        if (payload === 'pong' || payload.type === 'pong') {
          return
        }

        // 分发给所有消息处理器
        this.messageHandlers.forEach((handler) => handler(payload))
      } catch {
        // 非 JSON 消息（如 pong 文本），忽略
      }
    }

    this.ws.onclose = (event: CloseEvent) => {
      this._connected = false
      this.clearHeartbeat()
      console.log('[WebSocket] 连接关闭:', event.code, event.reason)

      // 非主动断开时自动重连
      if (this.userId && event.code !== 1000) {
        this.scheduleReconnect()
      }
    }

    this.ws.onerror = (error: Event) => {
      console.error('[WebSocket] 连接错误:', error)
    }
  }

  /** 指数退避重连 */
  private scheduleReconnect(): void {
    if (this.reconnectAttempts >= this.maxReconnectAttempts) {
      console.warn('[WebSocket] 超过最大重连次数，停止重连')
      return
    }

    // 指数退避: 1s, 2s, 4s, 8s, 16s, 30s, 30s, ...
    const delay = Math.min(1000 * Math.pow(2, this.reconnectAttempts), 30000)
    this.reconnectAttempts++

    console.log(`[WebSocket] ${delay}ms 后尝试第 ${this.reconnectAttempts} 次重连...`)

    this.reconnectTimer = setTimeout(() => {
      this.createConnection()
    }, delay)
  }

  /** 心跳：每 30s 发送 ping */
  private startHeartbeat(): void {
    this.clearHeartbeat()
    this.heartbeatTimer = setInterval(() => {
      if (this.ws?.readyState === WebSocket.OPEN) {
        this.ws.send('ping')
      }
    }, 30000)
  }

  /** 清除心跳定时器 */
  private clearHeartbeat(): void {
    if (this.heartbeatTimer) {
      clearInterval(this.heartbeatTimer)
      this.heartbeatTimer = null
    }
  }

  /** 清除所有定时器 */
  private clearTimers(): void {
    this.clearHeartbeat()
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer)
      this.reconnectTimer = null
    }
  }
}

/** 全局 WebSocket 单例 */
export const wsClient = new WebSocketClient()
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/utils/websocket.ts
git commit -m "feat(frontend): add WebSocket client with auto-reconnect and heartbeat"
```

---

### Task 3: Pinia notification store (stores/notification.ts)

- [ ] **Step 1: Create notification store**

Create `frontend/src/stores/notification.ts`:

```typescript
import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { wsClient } from '@/utils/websocket'
import { getUnreadCount } from '@/api/notification'
import { useUserStore } from '@/stores/user'
import { ElNotification } from 'element-plus'
import type { NotificationVO } from '@/types/api'

export const useNotificationStore = defineStore('notification', () => {
  const unreadCount = ref(0)
  const connecting = ref(false)

  const hasUnread = computed(() => unreadCount.value > 0)

  /** 获取未读数量（HTTP 轮询兜底） */
  async function fetchUnreadCount(): Promise<void> {
    try {
      const res: any = await getUnreadCount()
      unreadCount.value = res.data?.count ?? 0
    } catch {
      // 静默失败
    }
  }

  /** 连接 WebSocket */
  function connect(): void {
    const userStore = useUserStore()
    const userId = userStore.userInfo?.id

    if (!userId || wsClient.isConnected) return

    connecting.value = true

    // 先 HTTP 获取初始未读数
    fetchUnreadCount()

    // 连接 WebSocket
    wsClient.connect(userId, handleWebSocketMessage)

    // 标记连接完成
    connecting.value = false
  }

  /** 处理 WebSocket 收到的消息 */
  function handleWebSocketMessage(payload: any): void {
    // 后端推送格式: { type: "NEW_NOTIFICATION", data: NotificationVO }
    // 后端推送格式: { type: "CONNECTED", data: { message: "..." } }

    if (payload.type === 'NEW_NOTIFICATION' && payload.data) {
      const notification = payload.data as NotificationVO

      // 增加未读计数
      unreadCount.value++

      // 弹出 ElNotification
      ElNotification({
        title: notification.title,
        message: notification.content,
        type: getNotificationElType(notification.type),
        duration: 5000,
      })
    }
  }

  /** 断开 WebSocket */
  function disconnect(): void {
    wsClient.disconnect()
    unreadCount.value = 0
    connecting.value = false
  }

  /** 增加未读数（手动调用） */
  function incrementUnread(): void {
    unreadCount.value++
  }

  /** 清除未读数（标记全部已读后调用） */
  function clearUnread(): void {
    unreadCount.value = 0
  }

  return {
    unreadCount,
    connecting,
    hasUnread,
    fetchUnreadCount,
    connect,
    disconnect,
    incrementUnread,
    clearUnread,
  }
})

/** 根据通知类型返回 ElNotification type */
function getNotificationElType(type: string): 'success' | 'warning' | 'info' | 'error' {
  const map: Record<string, 'success' | 'warning' | 'info' | 'error'> = {
    ORDER: 'info',
    SYSTEM: 'warning',
    PROMOTION: 'success',
  }
  return map[type] ?? 'info'
}
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/stores/notification.ts
git commit -m "feat(frontend): add Pinia notification store with WebSocket lifecycle and ElNotification"
```

---

### Task 4: ProfileView (个人中心)

- [ ] **Step 1: Implement ProfileView**

Replace `frontend/src/views/user/ProfileView.vue`:

```vue
<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { useUserStore } from '@/stores/user'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { formatDate } from '@/utils/format'

const userStore = useUserStore()

const formRef = ref<FormInstance>()
const loading = ref(false)
const editing = ref(false)

const form = reactive({
  nickname: '',
  email: '',
  phone: '',
  avatar: '',
})

const rules: FormRules = {
  nickname: [
    { max: 50, message: '昵称不超过 50 个字符', trigger: 'blur' },
  ],
  email: [
    { type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' },
  ],
  phone: [
    { pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号', trigger: 'blur' },
  ],
}

/** 加载用户信息到表单 */
function loadUserInfo() {
  const user = userStore.userInfo
  if (user) {
    form.nickname = user.nickname || ''
    form.email = user.email || ''
    form.phone = user.phone || ''
    form.avatar = user.avatar || ''
  }
}

/** 进入编辑模式 */
function startEdit() {
  loadUserInfo()
  editing.value = true
}

/** 取消编辑 */
function cancelEdit() {
  editing.value = false
}

/** 保存用户信息 */
async function handleSave() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await userStore.updateUserInfo({
      nickname: form.nickname || undefined,
      email: form.email || undefined,
      phone: form.phone || undefined,
      avatar: form.avatar || undefined,
    })
    ElMessage.success('个人信息已更新')
    editing.value = false
  } catch {
    // 错误已由 Axios 拦截器处理
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  // 如果还没有用户信息，从后端获取
  if (!userStore.userInfo) {
    userStore.fetchUserInfo()
  }
  loadUserInfo()
})
</script>

<template>
  <div class="profile-page">
    <el-card class="profile-card">
      <template #header>
        <div class="card-header">
          <span class="title">个人信息</span>
          <el-button v-if="!editing" type="primary" size="small" @click="startEdit">
            编辑
          </el-button>
          <template v-else>
            <el-button type="primary" size="small" :loading="loading" @click="handleSave">
              保存
            </el-button>
            <el-button size="small" @click="cancelEdit">
              取消
            </el-button>
          </template>
        </div>
      </template>

      <!-- 查看模式 -->
      <el-descriptions v-if="!editing" :column="1" border>
        <el-descriptions-item label="用户名">
          {{ userStore.userInfo?.username || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="昵称">
          {{ userStore.userInfo?.nickname || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="邮箱">
          {{ userStore.userInfo?.email || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="手机号">
          {{ userStore.userInfo?.phone || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="头像">
          <el-avatar
            v-if="userStore.userInfo?.avatar"
            :src="userStore.userInfo.avatar"
            :size="64"
          />
          <span v-else>未设置</span>
        </el-descriptions-item>
        <el-descriptions-item label="角色">
          <el-tag :type="userStore.isAdmin ? 'danger' : 'info'" size="small">
            {{ userStore.isAdmin ? '管理员' : '普通用户' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="注册时间">
          {{ formatDate(userStore.userInfo?.createTime) }}
        </el-descriptions-item>
      </el-descriptions>

      <!-- 编辑模式 -->
      <el-form v-else ref="formRef" :model="form" :rules="rules" label-width="80px" style="max-width: 500px;">
        <el-form-item label="用户名">
          <el-input :model-value="userStore.userInfo?.username" disabled />
          <div class="form-tip">用户名不可修改</div>
        </el-form-item>
        <el-form-item label="昵称" prop="nickname">
          <el-input v-model="form.nickname" placeholder="请输入昵称" maxlength="50" show-word-limit />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" placeholder="请输入邮箱" />
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" placeholder="请输入手机号" maxlength="11" />
        </el-form-item>
        <el-form-item label="头像" prop="avatar">
          <el-input v-model="form.avatar" placeholder="请输入头像 URL" />
          <div class="form-tip">输入头像图片的 URL 地址</div>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.profile-page {
  max-width: 800px;
  margin: 0 auto;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.card-header .title {
  font-size: 18px;
  font-weight: 600;
}

.form-tip {
  font-size: 12px;
  color: #999;
  margin-top: 4px;
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/user/ProfileView.vue
git commit -m "feat(frontend): implement ProfileView with view/edit modes and user info form"
```

---

### Task 5: AddressView (地址管理) + AddressForm component

- [ ] **Step 1: Create reusable AddressForm component**

Create `frontend/src/components/AddressForm.vue`:

```vue
<script setup lang="ts">
import { ref, reactive, watch } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'

const props = defineProps<{
  modelValue?: boolean
  addressData?: {
    receiverName: string
    phone: string
    province: string
    city: string
    district: string
    detail: string
    isDefault: number
  } | null
  loading?: boolean
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'submit', data: {
    receiverName: string
    phone: string
    province: string
    city: string
    district: string
    detail: string
    isDefault: number
  }): void
}>()

const formRef = ref<FormInstance>()
const visible = ref(false)

const form = reactive({
  receiverName: '',
  phone: '',
  province: '',
  city: '',
  district: '',
  detail: '',
  isDefault: 0 as number,
})

const rules: FormRules = {
  receiverName: [
    { required: true, message: '请输入收货人姓名', trigger: 'blur' },
  ],
  phone: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号', trigger: 'blur' },
  ],
  province: [{ required: true, message: '请输入省份', trigger: 'blur' }],
  city: [{ required: true, message: '请输入城市', trigger: 'blur' }],
  district: [{ required: true, message: '请输入区/县', trigger: 'blur' }],
  detail: [{ required: true, message: '请输入详细地址', trigger: 'blur' }],
}

// 双向绑定 visible
watch(() => props.modelValue, (val) => {
  visible.value = val ?? false
  if (val && props.addressData) {
    // 编辑模式：填充已有数据
    Object.assign(form, props.addressData)
  } else if (val) {
    // 新增模式：重置表单
    resetForm()
  }
}, { immediate: true })

watch(visible, (val) => {
  emit('update:modelValue', val)
})

function resetForm() {
  form.receiverName = ''
  form.phone = ''
  form.province = ''
  form.city = ''
  form.district = ''
  form.detail = ''
  form.isDefault = 0
  formRef.value?.resetFields()
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  emit('submit', { ...form })
}

function handleClose() {
  visible.value = false
  resetForm()
}

defineExpose({ resetForm })
</script>

<template>
  <el-dialog
    :model-value="visible"
    :title="addressData ? '编辑地址' : '新增地址'"
    width="500px"
    @close="handleClose"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
      <el-form-item label="收货人" prop="receiverName">
        <el-input v-model="form.receiverName" placeholder="请输入收货人姓名" />
      </el-form-item>
      <el-form-item label="手机号" prop="phone">
        <el-input v-model="form.phone" placeholder="请输入手机号" maxlength="11" />
      </el-form-item>
      <el-form-item label="省份" prop="province">
        <el-input v-model="form.province" placeholder="请输入省份" />
      </el-form-item>
      <el-form-item label="城市" prop="city">
        <el-input v-model="form.city" placeholder="请输入城市" />
      </el-form-item>
      <el-form-item label="区/县" prop="district">
        <el-input v-model="form.district" placeholder="请输入区/县" />
      </el-form-item>
      <el-form-item label="详细地址" prop="detail">
        <el-input
          v-model="form.detail"
          type="textarea"
          :rows="2"
          placeholder="请输入详细地址"
          maxlength="200"
          show-word-limit
        />
      </el-form-item>
      <el-form-item label="默认地址">
        <el-switch
          v-model="form.isDefault"
          :active-value="1"
          :inactive-value="0"
        />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="handleClose">取消</el-button>
      <el-button type="primary" :loading="loading" @click="handleSubmit">
        {{ addressData ? '保存' : '新增' }}
      </el-button>
    </template>
  </el-dialog>
</template>
```

- [ ] **Step 2: Implement AddressView**

Replace `frontend/src/views/user/AddressView.vue`:

```vue
<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { getAddressList, addAddress, updateAddress, deleteAddress } from '@/api/address'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { UserAddress } from '@/types/api'
import AddressForm from '@/components/AddressForm.vue'

const addresses = ref<UserAddress[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const editingAddress = ref<UserAddress | null>(null)
const submitLoading = ref(false)

/** 加载地址列表 */
async function fetchAddresses() {
  loading.value = true
  try {
    const res: any = await getAddressList()
    addresses.value = res.data || []
  } catch {
    // 错误已由拦截器处理
  } finally {
    loading.value = false
  }
}

/** 新增地址 */
function openAddDialog() {
  editingAddress.value = null
  dialogVisible.value = true
}

/** 编辑地址 */
function openEditDialog(address: UserAddress) {
  editingAddress.value = {
    receiverName: address.receiverName,
    phone: address.phone,
    province: address.province,
    city: address.city,
    district: address.district,
    detail: address.detail,
    isDefault: address.isDefault,
  }
  dialogVisible.value = true
}

/** 提交地址表单 */
async function handleAddressSubmit(data: {
  receiverName: string
  phone: string
  province: string
  city: string
  district: string
  detail: string
  isDefault: number
}) {
  submitLoading.value = true
  try {
    if (editingAddress.value) {
      // 编辑模式
      await updateAddress(editingAddress.value.id, data)
      ElMessage.success('地址已更新')
    } else {
      // 新增模式
      await addAddress(data)
      ElMessage.success('地址已添加')
    }
    dialogVisible.value = false
    editingAddress.value = null
    await fetchAddresses()
  } catch {
    // 错误已由拦截器处理
  } finally {
    submitLoading.value = false
  }
}

/** 删除地址 */
async function handleDelete(address: UserAddress) {
  try {
    await ElMessageBox.confirm(
      `确定要删除「${address.receiverName} - ${address.province}${address.city}${address.district}${address.detail}」吗？`,
      '删除确认',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' }
    )
    await deleteAddress(address.id)
    ElMessage.success('地址已删除')
    await fetchAddresses()
  } catch {
    // 用户取消或删除失败
  }
}

/** 格式化完整地址 */
function formatFullAddress(addr: UserAddress): string {
  return `${addr.province}${addr.city}${addr.district}${addr.detail}`
}

onMounted(() => {
  fetchAddresses()
})
</script>

<template>
  <div class="address-page">
    <div class="page-header">
      <h2>地址管理</h2>
      <el-button type="primary" @click="openAddDialog">新增地址</el-button>
    </div>

    <div v-loading="loading" class="address-list">
      <el-empty v-if="!loading && addresses.length === 0" description="暂无收货地址，请点击上方按钮添加" />

      <el-card
        v-for="addr in addresses"
        :key="addr.id"
        class="address-card"
        shadow="hover"
      >
        <div class="address-content">
          <div class="address-header">
            <span class="receiver-name">{{ addr.receiverName }}</span>
            <span class="phone">{{ addr.phone }}</span>
            <el-tag v-if="addr.isDefault === 1" type="success" size="small" class="default-tag">
              默认
            </el-tag>
          </div>
          <div class="address-text">{{ formatFullAddress(addr) }}</div>
        </div>
        <div class="address-actions">
          <el-button text type="primary" size="small" @click="openEditDialog(addr)">
            编辑
          </el-button>
          <el-button text type="danger" size="small" @click="handleDelete(addr)">
            删除
          </el-button>
        </div>
      </el-card>
    </div>

    <!-- 新增/编辑地址弹窗 -->
    <AddressForm
      v-model="dialogVisible"
      :address-data="editingAddress"
      :loading="submitLoading"
      @submit="handleAddressSubmit"
    />
  </div>
</template>

<style scoped>
.address-page {
  max-width: 800px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}

.page-header h2 {
  font-size: 20px;
  font-weight: 600;
}

.address-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.address-card {
  border-radius: 8px;
}

.address-card :deep(.el-card__body) {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.address-content {
  flex: 1;
}

.address-header {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 8px;
}

.receiver-name {
  font-size: 16px;
  font-weight: 600;
}

.phone {
  color: #666;
  font-size: 14px;
}

.default-tag {
  margin-left: auto;
}

.address-text {
  color: #666;
  font-size: 14px;
  line-height: 1.5;
}

.address-actions {
  display: flex;
  gap: 4px;
  flex-shrink: 0;
}
</style>
```

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/components/AddressForm.vue frontend/src/views/user/AddressView.vue
git commit -m "feat(frontend): implement AddressView with CRUD and reusable AddressForm component"
```

---

### Task 6: NotificationView (消息通知)

- [ ] **Step 1: Implement NotificationView**

Replace `frontend/src/views/notification/NotificationView.vue`:

```vue
<script setup lang="ts">
import { ref, onMounted } from 'vue'
import {
  getNotifications,
  markNotificationRead,
  markAllNotificationsRead,
} from '@/api/notification'
import { useNotificationStore } from '@/stores/notification'
import { ElMessage } from 'element-plus'
import type { NotificationVO } from '@/types/api'
import { formatDateTime, getNotificationTypeText } from '@/utils/format'

const notificationStore = useNotificationStore()

const notifications = ref<NotificationVO[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const loading = ref(false)

/** 获取通知类型对应的 Tag type */
function getTypeTag(type: string): '' | 'success' | 'warning' | 'info' | 'danger' {
  const map: Record<string, '' | 'success' | 'warning' | 'info' | 'danger'> = {
    ORDER: '',
    SYSTEM: 'warning',
    PROMOTION: 'success',
  }
  return map[type] ?? 'info'
}

/** 加载通知列表 */
async function fetchNotifications() {
  loading.value = true
  try {
    const res: any = await getNotifications(pageNum.value, pageSize.value)
    notifications.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch {
    // 错误已由拦截器处理
  } finally {
    loading.value = false
  }
}

/** 标记单条通知已读 */
async function handleMarkRead(notification: NotificationVO) {
  if (notification.isRead === 1) return

  try {
    await markNotificationRead(notification.id)
    notification.isRead = 1
    // 刷新未读数
    await notificationStore.fetchUnreadCount()
  } catch {
    // 错误已由拦截器处理
  }
}

/** 标记全部已读 */
async function handleMarkAllRead() {
  try {
    await markAllNotificationsRead()
    // 刷新列表和未读数
    notifications.value.forEach((n) => {
      n.isRead = 1
    })
    notificationStore.clearUnread()
    ElMessage.success('已全部标记为已读')
  } catch {
    // 错误已由拦截器处理
  }
}

/** 页码变更 */
function handlePageChange(page: number) {
  pageNum.value = page
  fetchNotifications()
}

onMounted(() => {
  fetchNotifications()
})
</script>

<template>
  <div class="notification-page">
    <div class="page-header">
      <h2>消息通知</h2>
      <el-button
        type="primary"
        plain
        size="small"
        :disabled="notificationStore.unreadCount === 0"
        @click="handleMarkAllRead"
      >
        全部已读
      </el-button>
    </div>

    <div v-loading="loading" class="notification-list">
      <el-empty v-if="!loading && notifications.length === 0" description="暂无消息" />

      <div
        v-for="item in notifications"
        :key="item.id"
        class="notification-item"
        :class="{ unread: item.isRead === 0 }"
        @click="handleMarkRead(item)"
      >
        <div class="notification-left">
          <el-tag :type="getTypeTag(item.type)" size="small" class="type-tag">
            {{ getNotificationTypeText(item.type) }}
          </el-tag>
          <div class="notification-body">
            <div class="notification-title">{{ item.title }}</div>
            <div class="notification-content">{{ item.content }}</div>
          </div>
        </div>
        <div class="notification-right">
          <span v-if="item.isRead === 0" class="unread-dot" />
          <span class="notification-time">{{ formatDateTime(item.createTime) }}</span>
        </div>
      </div>
    </div>

    <div v-if="total > pageSize" class="pagination-wrapper">
      <el-pagination
        :current-page="pageNum"
        :page-size="pageSize"
        :total="total"
        layout="prev, pager, next"
        @current-change="handlePageChange"
      />
    </div>
  </div>
</template>

<style scoped>
.notification-page {
  max-width: 800px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 20px;
}

.page-header h2 {
  font-size: 20px;
  font-weight: 600;
}

.notification-list {
  display: flex;
  flex-direction: column;
  gap: 1px;
  background: #ebeef5;
  border-radius: 8px;
  overflow: hidden;
}

.notification-item {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 16px;
  background: #fff;
  cursor: pointer;
  transition: background 0.2s;
}

.notification-item:hover {
  background: #f5f7fa;
}

.notification-item.unread {
  background: #ecf5ff;
}

.notification-item.unread:hover {
  background: #d9ecff;
}

.notification-left {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  flex: 1;
  min-width: 0;
}

.type-tag {
  flex-shrink: 0;
  margin-top: 2px;
}

.notification-body {
  flex: 1;
  min-width: 0;
}

.notification-title {
  font-size: 15px;
  font-weight: 500;
  color: #303133;
  margin-bottom: 4px;
}

.notification-content {
  font-size: 13px;
  color: #909399;
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.notification-right {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
  flex-shrink: 0;
}

.unread-dot {
  width: 8px;
  height: 8px;
  background: #409eff;
  border-radius: 50%;
}

.notification-time {
  font-size: 12px;
  color: #c0c4cc;
  white-space: nowrap;
}

.pagination-wrapper {
  display: flex;
  justify-content: center;
  margin-top: 20px;
}
</style>
```

- [ ] **Step 2: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/views/notification/NotificationView.vue
git commit -m "feat(frontend): implement NotificationView with pagination, read status, and mark-all-read"
```

---

### Task 7: Integrate WebSocket into app lifecycle + DefaultLayout badge

This task integrates the notification store with the login/logout flow and updates the DefaultLayout to show the unread badge and handle popup notifications.

- [ ] **Step 1: Update DefaultLayout to use notification store**

Edit `frontend/src/layouts/DefaultLayout.vue`. Replace the entire file:

```vue
<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { useNotificationStore } from '@/stores/notification'
import { Search } from '@element-plus/icons-vue'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const notificationStore = useNotificationStore()

const searchKeyword = ref('')

const isLoggedIn = computed(() => userStore.isLoggedIn)
const isAdmin = computed(() => userStore.isAdmin)
const displayName = computed(() => userStore.username)
const unreadCount = computed(() => notificationStore.unreadCount)

// 登录后连接 WebSocket 并获取未读数
onMounted(() => {
  if (isLoggedIn.value) {
    notificationStore.connect()
  }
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

function goAddresses() {
  router.push('/user/addresses')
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
  notificationStore.disconnect()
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
              <el-button text @click="goNotifications">
                <el-icon><Bell /></el-icon>
                消息
              </el-button>
            </el-badge>
            <el-button text @click="goCart">购物车</el-button>
            <el-button text @click="goOrders">我的订单</el-button>
            <el-button text @click="goSeckill">秒杀</el-button>
            <el-dropdown @command="handleLogout">
              <span class="user-name">{{ displayName }} ▾</span>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item @click="goProfile">个人中心</el-dropdown-item>
                  <el-dropdown-item @click="goAddresses">地址管理</el-dropdown-item>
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

Key changes from Phase 1 DefaultLayout:
1. Imported `useNotificationStore` and `Bell` icon
2. `unreadCount` is now a computed from `notificationStore.unreadCount` (replaces the static `ref(0)`)
3. `onMounted` calls `notificationStore.connect()` when logged in
4. `handleLogout` calls `notificationStore.disconnect()` before `userStore.logout()`
5. Added "地址管理" dropdown item
6. Message button uses `<el-icon><Bell /></el-icon>` for better visual

- [ ] **Step 2: Update router guards to connect/disconnect WebSocket on navigation**

Edit `frontend/src/router/guards.ts`. Replace the entire file:

```typescript
import type { Router } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { useNotificationStore } from '@/stores/notification'

export function setupRouterGuards(router: Router) {
  router.beforeEach((to, _from, next) => {
    // 更新页面标题
    document.title = `${to.meta.title || 'B2C商城'} - B2C电商平台`

    const userStore = useUserStore()
    userStore.restoreSession()

    // 公开页面直接放行
    if (to.meta.public) {
      next()
      return
    }

    // 需要登录但未登录 → 跳转登录
    if (to.meta.requiresAuth && !userStore.isLoggedIn) {
      next({ path: '/login', query: { redirect: to.fullPath } })
      return
    }

    // 需要管理员权限
    if (to.meta.requiresAdmin && !userStore.isAdmin) {
      next('/')
      return
    }

    next()
  })

  // 全局后置守卫：在路由跳转完成后确保 WebSocket 状态与登录态同步
  router.afterEach(() => {
    const userStore = useUserStore()
    const notificationStore = useNotificationStore()

    if (userStore.isLoggedIn && !notificationStore.connecting && !notificationStore.unreadCount) {
      // 已登录但 WebSocket 未连接，尝试连接（首次进入需要认证的页面）
      notificationStore.connect()
    }
  })
}
```

- [ ] **Step 3: Commit**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/src/layouts/DefaultLayout.vue frontend/src/router/guards.ts
git commit -m "feat(frontend): integrate WebSocket lifecycle in DefaultLayout and router guards"
```

---

### Task 8: Verification and final commit

- [ ] **Step 1: TypeScript type check**

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend
npx vue-tsc --noEmit
```

Expected: No errors. If there are errors, fix them before proceeding.

- [ ] **Step 2: Manual verification**

Start frontend dev server:

```bash
cd D:/AppCode/langchain/ecommerce-platform/frontend
npm run dev
```

Verify the following scenarios:

1. **个人中心**
   - Navigate to `/user/profile` (must be logged in)
   - User info displayed in descriptions (username, nickname, email, phone, avatar, role, registration date)
   - Click "编辑" → form pre-filled with current data
   - Edit fields, click "保存" → success message, info updated
   - Click "取消" → back to view mode
   - Form validation works (invalid email shows error, invalid phone shows error)

2. **地址管理**
   - Navigate to `/user/addresses` (must be logged in)
   - Empty state shown when no addresses
   - Click "新增地址" → dialog opens with empty form
   - Fill all required fields, submit → address added to list
   - Click "编辑" on address → dialog opens with pre-filled data
   - Modify and save → address updated
   - Click "删除" → confirmation dialog → address removed
   - Default address shown with "默认" tag

3. **消息通知**
   - Navigate to `/notifications` (must be logged in)
   - Notification list with pagination
   - Each item shows: type badge, title, content, time, read/unread status
   - Unread items have blue background and blue dot
   - Click unread notification → marks read, background changes
   - "全部已读" button → all marked read, badge in header clears
   - Pagination works

4. **WebSocket + Header Badge**
   - Login → WebSocket connects (check browser console for `[WebSocket] 连接成功`)
   - Header shows notification bell with unread badge count
   - Logout → WebSocket disconnects (check console for `[WebSocket] 连接关闭`)
   - Badge clears on logout

5. **WebSocket Reconnection**
   - Stop backend server → WebSocket connection closes → client attempts reconnect (check console)
   - Restart backend → client reconnects successfully

- [ ] **Step 3: Final commit (if any fixes were needed)**

```bash
cd D:/AppCode/langchain/ecommerce-platform
git add frontend/
git commit -m "feat(frontend): complete Phase 4 - user center, address management, notifications with WebSocket"
```

---

## Phase 4 Completion Checklist

- [ ] API modules created: `api/user.ts`, `api/address.ts`, `api/notification.ts`
- [ ] `UnreadCountVO` type added to `types/api.ts`
- [ ] WebSocket client (`utils/websocket.ts`) with auto-reconnect (exponential backoff) and heartbeat
- [ ] Pinia notification store managing WebSocket lifecycle and unread count
- [ ] `ProfileView` with view/edit modes, form validation, and save functionality
- [ ] `AddressForm` reusable component (shared with checkout flow)
- [ ] `AddressView` with address list, add/edit dialog, delete confirmation
- [ ] `NotificationView` with pagination, read/unread status, mark-all-read
- [ ] DefaultLayout integrates notification badge (ElBadge) and Bell icon
- [ ] Router guards ensure WebSocket connects after login, disconnects on logout
- [ ] ElNotification popup triggered on incoming WebSocket message
- [ ] TypeScript compilation passes with no errors

## Phase 4 Summary

Phase 4 adds the user account management layer and real-time notification system. Key deliverables:

- **WebSocket client** -- Native WebSocket API with exponential backoff reconnection, heartbeat ping/pong, and clean lifecycle management. No external dependencies.
- **Notification store** -- Pinia store coordinates WebSocket connection based on login state, manages unread count, and triggers ElNotification popups for real-time alerts.
- **ProfileView** -- View/edit toggle pattern with el-descriptions for read-only display and el-form for editing. Validates email/phone format.
- **AddressView + AddressForm** -- CRUD operations for shipping addresses. Reusable AddressForm dialog component can be imported by the checkout page in future phases.
- **NotificationView** -- Paginated list with visual distinction between read/unread items, type-based color tags, and one-click mark-read on item click.
- **DefaultLayout integration** -- Bell icon with ElBadge showing unread count in header. Dropdown menu includes address management link. WebSocket connects on mount (if logged in) and disconnects on logout.

## Commit Style Reference

```
feat(frontend): add user, address, notification API modules and UnreadCountVO type
feat(frontend): add WebSocket client with auto-reconnect and heartbeat
feat(frontend): add Pinia notification store with WebSocket lifecycle and ElNotification
feat(frontend): implement ProfileView with view/edit modes and user info form
feat(frontend): implement AddressView with CRUD and reusable AddressForm component
feat(frontend): implement NotificationView with pagination, read status, and mark-all-read
feat(frontend): integrate WebSocket lifecycle in DefaultLayout and router guards
feat(frontend): complete Phase 4 - user center, address management, notifications with WebSocket
```
