import request from './request'
import type { Result, User, UpdateUserRequest } from '@/types/api'

/** 获取当前用户信息 */
export function getUserInfo(): Promise<Result<User>> {
  return request.get('/api/user/info')
}

/** 更新用户信息 */
export function updateUserInfo(data: UpdateUserRequest): Promise<Result<void>> {
  return request.put('/api/user/info', data)
}
