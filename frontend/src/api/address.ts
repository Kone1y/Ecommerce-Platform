import request from './request'
import type { Result, UserAddress, AddressRequest } from '@/types/api'

/** 获取地址列表 */
export function getAddressList(): Promise<Result<UserAddress[]>> {
  return request.get('/api/addresses')
}

/** 获取默认地址 */
export function getDefaultAddress(): Promise<Result<UserAddress>> {
  return request.get('/api/addresses/default')
}

/** 新增地址 */
export function addAddress(data: AddressRequest): Promise<Result<number>> {
  return request.post('/api/addresses', data)
}

/** 修改地址 */
export function updateAddress(id: number, data: AddressRequest): Promise<Result<void>> {
  return request.put(`/api/addresses/${id}`, data)
}

/** 删除地址 */
export function deleteAddress(id: number): Promise<Result<void>> {
  return request.delete(`/api/addresses/${id}`)
}
