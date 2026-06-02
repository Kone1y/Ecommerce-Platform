import request from '../request'
import type { Result, SeckillProduct } from '@/types/api'

/** 秒杀创建/编辑请求体 */
export interface SeckillRequest {
  productId: number
  skuId: number
  seckillPrice: number
  totalStock: number
  startTime: string
  endTime: string
}

/** 获取秒杀商品列表（非分页） */
export function getAdminSeckillList(): Promise<Result<SeckillProduct[]>> {
  return request.get('/api/admin/seckill')
}

/** 获取秒杀商品详情 */
export function getAdminSeckillDetail(id: number): Promise<Result<SeckillProduct>> {
  return request.get(`/api/admin/seckill/${id}`)
}

/** 创建秒杀活动 */
export function createSeckill(data: SeckillRequest): Promise<Result<number>> {
  return request.post('/api/admin/seckill', data)
}

/** 更新秒杀活动 */
export function updateSeckill(id: number, data: Partial<SeckillRequest>): Promise<Result<void>> {
  return request.put(`/api/admin/seckill/${id}`, data)
}

/** 更新秒杀状态 */
export function updateSeckillStatus(id: number, status: number): Promise<Result<void>> {
  return request.put(`/api/admin/seckill/${id}/status`, { status })
}

/** 删除秒杀活动 */
export function deleteSeckill(id: number): Promise<Result<void>> {
  return request.delete(`/api/admin/seckill/${id}`)
}
