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
