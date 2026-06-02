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
