import request from './request'
import type { Result, PageResult, Product, ProductDetail, CategoryTreeItem } from '@/types/api'

/** Product list query params */
export interface ProductListParams {
  pageNum?: number
  pageSize?: number
  keyword?: string
  categoryId?: number
  minPrice?: number
  maxPrice?: number
  sortField?: string
  sortDirection?: string
}

/** Get category tree */
export function getCategoryTree(): Promise<Result<CategoryTreeItem[]>> {
  return request.get('/api/categories/tree')
}

/** Get product list (paginated) */
export function getProductList(params: ProductListParams): Promise<Result<PageResult<Product>>> {
  return request.get('/api/products', { params })
}

/** Get product detail by ID */
export function getProductDetail(id: number): Promise<Result<ProductDetail>> {
  return request.get(`/api/products/${id}`)
}
