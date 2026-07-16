const conditionLabels: Record<string, string> = {
  NEW: '새 상품',
  LIKE_NEW: '사용감 거의 없음',
  GOOD: '상태 좋음',
  FAIR: '사용감 있음',
  POOR: '수리·손질 필요',
}

const statusLabels: Record<string, string> = {
  ON_SALE: '판매 중',
  RESERVED: '예약 중',
  SOLD: '판매 완료',
  HIDDEN: '검토 중',
  DELETED: '삭제됨',
  REQUESTED: '구매 요청',
  ACCEPTED: '요청 수락',
  REJECTED: '요청 거절',
  PAYMENT_PENDING: '결제 대기',
  PAID: '결제 완료',
  PREPARING_SHIPMENT: '배송 준비',
  SHIPPED: '배송 중',
  DIRECT_MEETING_PENDING: '직거래 예정',
  DELIVERED: '배송 완료',
  PURCHASE_CONFIRMED: '구매 확정',
  COMPLETED: '거래 완료',
  CANCEL_REQUESTED: '취소 요청',
  CANCELLED: '거래 취소',
  REFUND_REQUESTED: '환불 요청',
  REFUNDED: '환불 완료',
  DISPUTED: '분쟁 처리 중',
}

const tradeLabels: Record<string, string> = {
  SHIPPING: '택배 거래',
  DIRECT: '직거래',
  BOTH: '직거래·택배',
}

export const won = (price: number) => `${new Intl.NumberFormat('ko-KR').format(price)}원`
export const conditionLabel = (value: string) => conditionLabels[value] ?? value
export const statusLabel = (value: string) => statusLabels[value] ?? value
export const tradeLabel = (value: string) => tradeLabels[value] ?? value
export const shortDate = (value?: string) =>
  value
    ? new Intl.DateTimeFormat('ko-KR', { month: 'short', day: 'numeric' }).format(new Date(value))
    : ''
export const dateTime = (value?: string) =>
  value
    ? new Intl.DateTimeFormat('ko-KR', {
        month: 'short',
        day: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
      }).format(new Date(value))
    : ''
