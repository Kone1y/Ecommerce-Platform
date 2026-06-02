import request from '../request'
import type { Result } from '@/types/api'
import type {
  DashboardOverviewVO,
  SalesTrendVO,
  TopProductVO,
  OrderStatusVO,
  UserRegistrationTrendVO,
} from '@/types/api'

export function getDashboardOverview(): Promise<Result<DashboardOverviewVO>> {
  return request.get('/api/admin/dashboard/overview')
}

export function getSalesTrend(days: number = 7): Promise<Result<SalesTrendVO[]>> {
  return request.get('/api/admin/dashboard/sales-trend', { params: { days } })
}

export function getTopProducts(limit: number = 10): Promise<Result<TopProductVO[]>> {
  return request.get('/api/admin/dashboard/top-products', { params: { limit } })
}

export function getOrderStatusDistribution(): Promise<Result<OrderStatusVO[]>> {
  return request.get('/api/admin/dashboard/order-status')
}

export function getUserRegistrationTrend(days: number = 7): Promise<Result<UserRegistrationTrendVO[]>> {
  return request.get('/api/admin/dashboard/user-registration-trend', { params: { days } })
}
