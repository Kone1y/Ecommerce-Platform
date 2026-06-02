import request from './request'
import type { Result, PageResult, SearchResultVO, SuggestVO } from '@/types/api'

/** Search query params */
export interface SearchParams {
  keyword?: string
  page?: number
  size?: number
  categoryId?: number
  minPrice?: number
  maxPrice?: number
  sort?: string
}

/** Search products */
export function searchProducts(params: SearchParams): Promise<Result<PageResult<SearchResultVO>>> {
  return request.get('/api/search', { params })
}

/** Get search suggestions */
export function searchSuggest(keyword: string): Promise<Result<SuggestVO[]>> {
  return request.get('/api/search/suggest', { params: { keyword } })
}
