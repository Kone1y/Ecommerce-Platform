import request from './request'
import type { Result, CartItemVO } from '@/types/api'

/** Add item to cart */
export function addCartItem(data: { productId: number; skuId: number; quantity: number }): Promise<Result<void>> {
  return request.post('/api/cart', data)
}

/** Get cart list */
export function getCartList(): Promise<Result<CartItemVO[]>> {
  return request.get('/api/cart')
}

/** Update cart item quantity or checked status */
export function updateCartItem(id: number, data: { quantity?: number; checked?: number }): Promise<Result<void>> {
  return request.put(`/api/cart/${id}`, data)
}

/** Remove cart items by id list (JSON array body) */
export function removeCartItems(ids: number[]): Promise<Result<void>> {
  return request.delete('/api/cart', { data: ids })
}

/** Toggle check-all for cart items */
export function checkAllCartItems(checked: number): Promise<Result<void>> {
  return request.put('/api/cart/checkAll', null, { params: { checked } })
}
