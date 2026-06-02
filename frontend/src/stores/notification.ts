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
