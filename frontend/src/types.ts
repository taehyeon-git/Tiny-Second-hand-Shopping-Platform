export type UserRole = 'USER' | 'ADMIN'
export type ProductCondition = 'NEW' | 'LIKE_NEW' | 'GOOD' | 'FAIR' | 'POOR'
export type SaleStatus = 'ON_SALE' | 'RESERVED' | 'SOLD' | 'HIDDEN' | 'DELETED'
export type TradeMethod = 'SHIPPING' | 'DIRECT' | 'BOTH'

export interface UserSession {
  id: number
  email: string
  loginId: string
  nickname: string
  role: UserRole
  status: string
  region?: string
  lastLoginAt?: string
}

export interface ProductSummary {
  id: number
  title: string
  price: number
  condition: ProductCondition
  saleStatus: SaleStatus
  region: string
  tradeMethod: TradeMethod
  viewCount: number
  favoriteCount: number
  thumbnailUrl?: string
  createdAt: string
}

export interface ProductDetail extends ProductSummary {
  sellerId: number
  sellerNickname: string
  categoryId: number
  categoryName: string
  description: string
  shippingFeeIncluded: boolean
  favorite: boolean
  images: Array<{
    id: number
    imageUrl: string
    thumbnailUrl?: string
    sortOrder: number
    primary: boolean
  }>
  updatedAt: string
}

export interface Category {
  id: number
  name: string
  slug: string
}

export interface Page<T> {
  content: T[]
  totalElements: number
  totalPages: number
  number: number
  size: number
}

export interface ChatRoom {
  id: number
  productId: number
  productTitle: string
  productThumbnail?: string
  otherUserId: number
  otherNickname: string
  lastMessageAt?: string
  unreadCount: number
}

export interface ChatMessage {
  id: number
  roomId: number
  senderId?: number
  senderNickname: string
  type: string
  content: string
  createdAt: string
}

export interface Trade {
  id: number
  productId: number
  productTitle: string
  buyerId: number
  buyerNickname: string
  sellerId: number
  sellerNickname: string
  status: string
  tradeMethod: TradeMethod
  agreedPrice: number
  createdAt: string
  history: Array<{
    from?: string
    to: string
    actorId?: number
    reason?: string
    createdAt: string
  }>
}

export interface Delivery {
  id: number
  transactionId: number
  recipientName?: string
  maskedPhone?: string
  postalCode?: string
  address?: string
  detailAddress?: string
  courier?: string
  trackingNumber?: string
  status: string
}

export interface DirectSchedule {
  id: number
  transactionId: number
  proposerId: number
  location?: string
  meetingAt: string
  status: string
}

export interface PaymentProviderConfig {
  provider: 'mock' | 'toss-test'
  testMode: boolean
  clientKey?: string
}

export interface TossPaymentPreparation {
  paymentId: number
  transactionId: number
  clientKey: string
  customerKey: string
  orderId: string
  orderName: string
  amount: number
  currency: 'KRW'
  successUrl: string
  failUrl: string
  expiresAt: string
}

export interface PaymentResult {
  id: number
  transactionId: number
  provider: string
  providerPaymentId?: string
  amount: number
  status: string
  paidAt?: string
}

export interface ApiErrorBody {
  code?: string
  message?: string
  fieldErrors?: Array<{ field: string; message: string }>
  requestId?: string
}
