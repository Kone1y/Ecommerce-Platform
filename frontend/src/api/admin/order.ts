import request from '../request'
import type { Result, PageResult, Order, OrderItemVO } from '@/types/api'

/** 管理端订单查询参数 */
export interface AdminOrderQuery {
  pageNum?: number
  pageSize?: number
  orderNo?: string
  userId?: number | string
  status?: number | string
}

/** 分页查询订单列表 */
export function getAdminOrders(params: AdminOrderQuery): Promise<Result<PageResult<Order>>> {
  return request.get('/api/admin/orders', { params })
}

/** 获取订单详情 */
export function getAdminOrderDetail(id: number): Promise<Result<Order>> {
  return request.get(`/api/admin/orders/${id}`)
}

/** 获取订单商品明细 */
export function getAdminOrderItems(id: number): Promise<Result<OrderItemVO[]>> {
  return request.get(`/api/admin/orders/${id}/items`)
}

/** 订单发货 */
export function shipOrder(id: number): Promise<Result<void>> {
  return request.put(`/api/admin/orders/${id}/ship`)
}

/** 订单退款 */
export function refundOrder(id: number): Promise<Result<void>> {
  return request.put(`/api/admin/orders/${id}/refund`)
}
