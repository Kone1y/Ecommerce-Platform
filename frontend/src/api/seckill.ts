import request from './request'
import type { Result } from '@/types/api'

/** 秒杀列表项 */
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

/** 秒杀结果 */
export interface SeckillResultVO {
  seckillOrderId: number
  orderId: number
  status: number
  statusDesc: string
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
