import request from '../request'
import type { Result, Category } from '@/types/api'

export interface CategoryRequest {
  parentId: number
  name: string
  icon: string
  sort: number
}

export function getCategoryList(): Promise<Result<Category[]>> {
  return request.get('/api/categories/list')
}

export function createCategory(data: CategoryRequest): Promise<Result<void>> {
  return request.post('/api/categories', data)
}

export function updateCategory(id: number, data: CategoryRequest): Promise<Result<void>> {
  return request.put(`/api/categories/${id}`, data)
}

export function deleteCategory(id: number): Promise<Result<void>> {
  return request.delete(`/api/categories/${id}`)
}

export function updateCategoryStatus(id: number, status: number): Promise<Result<void>> {
  return request.put(`/api/categories/${id}/status`, null, { params: { status } })
}
