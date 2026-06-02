import request from './request'
import type { Result, UserAddress } from '@/types/api'

/** Get user address list */
export function getAddressList(): Promise<Result<UserAddress[]>> {
  return request.get('/api/addresses')
}

/** Get user default address */
export function getDefaultAddress(): Promise<Result<UserAddress>> {
  return request.get('/api/addresses/default')
}
