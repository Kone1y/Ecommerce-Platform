import request from './request'
import type { Result, SeckillProduct } from '@/types/api'

/** Get active seckill product list */
export function getSeckillList(): Promise<Result<SeckillProduct[]>> {
  return request.get('/api/seckill/list')
}
