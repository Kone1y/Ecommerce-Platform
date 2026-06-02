import request from './request'
import type { Result, LoginRequest, LoginResponse, RegisterRequest } from '@/types/api'

/** 用户登录 */
export function login(data: LoginRequest): Promise<Result<LoginResponse>> {
  return request.post('/api/auth/login', data)
}

/** 用户注册 */
export function register(data: RegisterRequest): Promise<Result<void>> {
  return request.post('/api/auth/register', data)
}
