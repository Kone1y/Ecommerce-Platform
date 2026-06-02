import request from '../request'
import type { Result, PageResult, Product } from '@/types/api'

export interface AdminProductListParams {
  pageNum?: number
  pageSize?: number
  name?: string
  categoryId?: number
  status?: number
}

export interface ProductSkuDTO {
  skuName: string
  price: number
  stock: number
}

export interface CreateProductRequest {
  name: string
  categoryId: number
  mainImage: string
  images: string[]
  description: string
  price: number
  status: number
  skuList: ProductSkuDTO[]
}

export interface UpdateProductRequest {
  name?: string
  categoryId?: number
  mainImage?: string
  images?: string[]
  description?: string
  price?: number
  status?: number
  skuList?: ProductSkuDTO[]
}

export function getAdminProductList(params: AdminProductListParams): Promise<Result<PageResult<Product>>> {
  return request.get('/api/admin/products', { params })
}

export function createProduct(data: CreateProductRequest): Promise<Result<number>> {
  return request.post('/api/admin/products', data)
}

export function updateProduct(id: number, data: UpdateProductRequest): Promise<Result<void>> {
  return request.put(`/api/admin/products/${id}`, data)
}

export function updateProductStatus(id: number, status: number): Promise<Result<void>> {
  return request.put(`/api/admin/products/${id}/status`, { status })
}

export function deleteProduct(id: number): Promise<Result<void>> {
  return request.delete(`/api/admin/products/${id}`)
}

export function uploadProductImage(file: File): Promise<Result<string>> {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/api/admin/products/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  })
}
