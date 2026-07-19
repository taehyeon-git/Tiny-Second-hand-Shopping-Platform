import { beforeEach, describe, expect, it, vi } from 'vitest'
import type { TossPaymentPreparation } from '../types'
import {
  clearPendingTossPayment,
  parseTossSuccess,
  readPendingTossPayment,
  requestTossPayment,
} from './tossPayments'

const preparation: TossPaymentPreparation = {
  paymentId: 91,
  transactionId: 42,
  clientKey: 'test_ck_frontend-key',
  customerKey: 'TINY_opaque-customer-key-1234567890',
  orderId: 'TINY-order_123',
  orderName: '중고 테스트 상품',
  amount: 50_000,
  currency: 'KRW',
  successUrl: 'http://localhost/payment/toss/success?transactionId=42',
  failUrl: 'http://localhost/payment/toss/fail?transactionId=42',
  expiresAt: '2026-07-19T10:10:00Z',
}

describe('Toss Payments SDK v2 integration', () => {
  beforeEach(() => {
    clearPendingTossPayment()
    delete window.TossPayments
  })

  it('requests card payment only with server-prepared values', async () => {
    const requestPayment = vi.fn().mockResolvedValue(undefined)
    const payment = vi.fn().mockReturnValue({ requestPayment })
    window.TossPayments = vi.fn().mockReturnValue({ payment })

    await requestTossPayment(preparation)

    expect(window.TossPayments).toHaveBeenCalledWith('test_ck_frontend-key')
    expect(payment).toHaveBeenCalledWith({ customerKey: preparation.customerKey })
    expect(requestPayment).toHaveBeenCalledWith({
      method: 'CARD',
      amount: { currency: 'KRW', value: 50_000 },
      orderId: preparation.orderId,
      orderName: preparation.orderName,
      successUrl: preparation.successUrl,
      failUrl: preparation.failUrl,
    })
    expect(readPendingTossPayment()).toEqual({ orderId: preparation.orderId, transactionId: 42 })
  })

  it('parses a valid callback and rejects manipulated values', () => {
    expect(parseTossSuccess(
      '?transactionId=42&paymentKey=payment_key_123&orderId=TINY-order_123&amount=50000',
    )).toEqual({
      transactionId: 42,
      paymentKey: 'payment_key_123',
      orderId: 'TINY-order_123',
      amount: 50_000,
    })
    expect(() => parseTossSuccess(
      '?transactionId=42&paymentKey=payment_key_123&orderId=bad&amount=-1',
    )).toThrow('결제 승인 정보가 올바르지 않습니다.')
  })
})
