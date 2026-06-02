import request from '../request'
import type { Result, PageResult, User } from '@/types/api'

/** 管理端用户查询参数 */
export interface AdminUserQuery {
  pageNum?: number
  pageSize?: number
  username?: string
  phone?: string
  status?: number | string
  role?: string
}

/** 分页查询用户列表 */
export function getAdminUsers(params: AdminUserQuery): Promise<Result<PageResult<User>>> {
  return request.get('/api/admin/users', { params })
}

/** 获取用户详情 */
export function getAdminUserDetail(id: number): Promise<Result<User>> {
  return request.get(`/api/admin/users/${id}`)
}

/** 更新用户状态（启用/禁用） */
export function updateUserStatus(id: number, status: number): Promise<Result<void>> {
  return request.put(`/api/admin/users/${id}/status`, { status })
}
