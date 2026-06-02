/** 格式化价格为人民币 */
export function formatPrice(price: number | string): string {
  const num = typeof price === 'string' ? parseFloat(price) : price
  return '¥' + num.toFixed(2)
}

/** 格式化日期时间 */
export function formatDateTime(dateStr: string | null | undefined): string {
  if (!dateStr) return '-'
  const d = new Date(dateStr)
  const pad = (n: number) => n.toString().padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`
}

/** 格式化日期（不含时间） */
export function formatDate(dateStr: string | null | undefined): string {
  if (!dateStr) return '-'
  const d = new Date(dateStr)
  const pad = (n: number) => n.toString().padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

/** 订单状态文本 */
const ORDER_STATUS_MAP: Record<number, string> = {
  0: '待支付',
  1: '已支付',
  2: '待发货',
  3: '已发货',
  4: '已完成',
  5: '已取消',
  6: '退款中',
  7: '已退款',
}

/** 订单状态颜色 (Element Plus tag type) */
const ORDER_STATUS_COLOR: Record<number, string> = {
  0: 'warning',
  1: 'primary',
  2: 'info',
  3: 'primary',
  4: 'success',
  5: 'info',
  6: 'warning',
  7: 'success',
}

export function getOrderStatusText(status: number): string {
  return ORDER_STATUS_MAP[status] ?? '未知'
}

export function getOrderStatusColor(status: number): string {
  return ORDER_STATUS_COLOR[status] ?? 'info'
}

/** 通知类型文本 */
const NOTIFICATION_TYPE_MAP: Record<string, string> = {
  ORDER: '订单通知',
  SYSTEM: '系统通知',
  PROMOTION: '促销活动',
}

export function getNotificationTypeText(type: string): string {
  return NOTIFICATION_TYPE_MAP[type] ?? type
}
