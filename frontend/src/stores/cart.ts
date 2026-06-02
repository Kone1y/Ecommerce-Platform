import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import type { CartItemVO } from '@/types/api'
import { getCartList, addCartItem, updateCartItem, removeCartItems, checkAllCartItems } from '@/api/cart'

export const useCartStore = defineStore('cart', () => {
  /** Cart item list */
  const cartItems = ref<CartItemVO[]>([])

  /** Total item count (for header badge) */
  const cartCount = computed(() => cartItems.value.length)

  /** Selected (checked) items */
  const selectedItems = computed(() => cartItems.value.filter((item) => item.checked === 1))

  /** Selected item count */
  const selectedCount = computed(() => selectedItems.value.length)

  /** Total price of selected items */
  const selectedTotalPrice = computed(() =>
    selectedItems.value.reduce((sum, item) => sum + item.skuPrice * item.quantity, 0)
  )

  /** Whether all items are checked */
  const isAllChecked = computed(() => {
    if (cartItems.value.length === 0) return false
    return cartItems.value.every((item) => item.checked === 1)
  })

  /** Fetch cart from backend */
  async function fetchCart() {
    const res: any = await getCartList()
    cartItems.value = res.data || []
  }

  /** Add item to cart */
  async function addItem(data: { productId: number; skuId: number; quantity: number }) {
    await addCartItem(data)
    await fetchCart()
  }

  /** Update item quantity */
  async function updateQuantity(id: number, quantity: number) {
    await updateCartItem(id, { quantity })
    await fetchCart()
  }

  /** Toggle item checked status */
  async function toggleCheck(id: number, checked: boolean) {
    await updateCartItem(id, { checked: checked ? 1 : 0 })
    await fetchCart()
  }

  /** Remove items by ids */
  async function removeItems(ids: number[]) {
    await removeCartItems(ids)
    await fetchCart()
  }

  /** Toggle check-all */
  async function toggleCheckAll(checked: boolean) {
    await checkAllCartItems(checked ? 1 : 0)
    await fetchCart()
  }

  return {
    cartItems,
    cartCount,
    selectedItems,
    selectedCount,
    selectedTotalPrice,
    isAllChecked,
    fetchCart,
    addItem,
    updateQuantity,
    toggleCheck,
    removeItems,
    toggleCheckAll,
  }
})
