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
