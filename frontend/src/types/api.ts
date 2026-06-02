/** 后端统一响应包装 */
export interface Result<T = any> {
  code: number
  message: string
  data: T
}

/** 分页响应 */
export interface PageResult<T> {
  records: T[]
  total: number
  current: number
  size: number
}

/** 用户 */
export interface User {
  id: number
  username: string
  email: string | null
  phone: string | null
  nickname: string | null
  avatar: string | null
  status: number
  role: string
  createTime: string
  updateTime: string
}

/** 登录请求 */
export interface LoginRequest {
  username: string
  password: string
}

/** 登录响应 */
export interface LoginResponse {
  accessToken: string
  refreshToken: string
  expiresIn: number
  username: string
  nickname: string | null
  role: string
}

/** 注册请求 */
export interface RegisterRequest {
  username: string
  password: string
  email?: string
  phone?: string
}

/** 修改用户信息 */
export interface UpdateUserRequest {
  nickname?: string
  email?: string
  phone?: string
  avatar?: string
}

/** 收货地址 */
export interface UserAddress {
  id: number
  userId: number
  receiverName: string
  phone: string
  province: string
  city: string
  district: string
  detail: string
  isDefault: number
  createTime: string
  updateTime: string
}

/** 地址请求 */
export interface AddressRequest {
  receiverName: string
  phone: string
  province: string
  city: string
  district: string
  detail: string
  isDefault?: number
}

/** 分类树 */
export interface CategoryTreeItem {
  id: number
  parentId: number
  name: string
  icon: string | null
  sort: number
  children: CategoryTreeItem[]
}

/** 商品 */
export interface Product {
  id: number
  name: string
  description: string
  categoryId: number
  mainImage: string | null
  images: string[]
  price: number
  status: number
  saleCount: number
  createTime: string
  updateTime: string
}

/** SKU 项 */
export interface SkuItem {
  id: number
  skuName: string
  price: number
  stock: number
  attributes: Record<string, string>
}

/** 商品详情 */
export interface ProductDetail extends Product {
  categoryName: string
  skuList: SkuItem[]
}

/** 购物车项 */
export interface CartItemVO {
  id: number
  productId: number
  skuId: number
  quantity: number
  checked: number
  productName: string
  productImage: string | null
  skuName: string
  skuPrice: number
  skuStock: number
  productStatus: number
  createTime: string
  updateTime: string
}

/** 订单 */
export interface Order {
  id: number
  orderNo: string
  userId: number
  totalAmount: number
  status: number
  payMethod: string | null
  payTime: string | null
  shippingTime: string | null
  finishTime: string | null
  addressSnapshot: any
  remark: string | null
  createTime: string
  updateTime: string
}

/** 订单列表项 */
export interface OrderListVO {
  id: number
  orderNo: string
  totalAmount: number
  status: number
  statusText: string
  createTime: string
}

/** 订单详情 */
export interface OrderDetailVO extends Order {
  statusText: string
  orderItems: OrderItemVO[]
}

/** 订单项 */
export interface OrderItemVO {
  id: number
  productId: number
  skuId: number
  productName: string
  productImage: string | null
  skuName: string
  quantity: number
  unitPrice: number
  totalPrice: number
}

/** 创建订单 */
export interface CreateOrderRequest {
  cartItemIds: number[]
  addressId: number
  remark?: string
}

/** 支付记录 */
export interface PaymentRecord {
  id: number
  orderId: number
  paymentNo: string
  paymentMethod: string
  amount: number
  status: number
  payTime: string | null
  createTime: string
}

/** 秒杀商品 */
export interface SeckillProduct {
  id: number
  productId: number
  skuId: number
  seckillPrice: number
  totalStock: number
  availableStock: number
  startTime: string
  endTime: string
  status: number
  createTime: string
}

/** 秒杀结果 */
export interface SeckillResultVO {
  seckillOrderId: number | null
  orderId: number | null
  status: number
  statusDesc: string
}

/** 搜索结果 */
export interface SearchResultVO {
  id: number
  name: string
  description: string
  categoryId: number
  categoryName: string
  mainImage: string | null
  price: number
  saleCount: number
  highlightName: string | null
}

/** 搜索建议 */
export interface SuggestVO {
  text: string
  productId: number
}

/** 通知 */
export interface NotificationVO {
  id: number
  title: string
  content: string
  type: string
  typeText: string
  isRead: number
  createTime: string
}

/** 仪表盘概览 */
export interface DashboardOverviewVO {
  totalUsers: number
  totalOrders: number
  totalSales: number
  todayOrders: number
  todaySales: number
}

/** 销售趋势 */
export interface SalesTrendVO {
  date: string
  orderCount: number
  salesAmount: number
}

/** 商品排行 */
export interface TopProductVO {
  productId: number
  productName: string
  mainImage: string | null
  totalQuantity: number
  totalAmount: number
}

/** 订单状态分布 */
export interface OrderStatusVO {
  status: number
  statusName: string
  count: number
}

/** 用户注册趋势 */
export interface UserRegistrationTrendVO {
  date: string
  count: number
}

/** 未读通知数量 */
export interface UnreadCountVO {
  count: number
}

/** WebSocket 消息 */
export interface WebSocketMessage {
  type: string
  data: any
}

/** 通知类型颜色映射 (Element Plus tag type) */
export type NotificationTagType = '' | 'success' | 'warning' | 'info' | 'danger'

/** 分类（扁平结构，用于管理端） */
export interface Category {
  id: number
  parentId: number
  name: string
  icon: string | null
  sort: number
  status: number
  createTime: string
}
