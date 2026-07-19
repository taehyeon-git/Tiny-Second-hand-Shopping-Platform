import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { TossPaymentFailPage, TossPaymentSuccessPage } from './TossPaymentResultPage'

const mocks = vi.hoisted(() => ({
  post: vi.fn(),
  ensureCsrf: vi.fn(),
}))

vi.mock('../lib/api', () => ({
  api: { post: mocks.post },
  ensureCsrf: mocks.ensureCsrf,
  errorMessage: (_error: unknown, fallback: string) => fallback,
}))

describe('Toss payment callback pages', () => {
  beforeEach(() => {
    mocks.post.mockReset()
    mocks.ensureCsrf.mockReset().mockResolvedValue(undefined)
    sessionStorage.clear()
  })

  it('shows approval loading and then confirms payment on the server', async () => {
    let resolveRequest!: (value: unknown) => void
    mocks.post.mockReturnValue(new Promise((resolve) => { resolveRequest = resolve }))
    render(
      <MemoryRouter initialEntries={[
        '/payment/toss/success?transactionId=42&paymentKey=payment_key_123&orderId=TINY-order_123&amount=50000',
      ]}>
        <TossPaymentSuccessPage />
      </MemoryRouter>,
    )

    expect(screen.getByText('결제 승인 확인 중')).toBeInTheDocument()
    resolveRequest({ data: { status: 'PAID' } })
    expect(await screen.findByText('결제 완료')).toBeInTheDocument()
    expect(mocks.post).toHaveBeenCalledWith('/payments/toss/confirm', {
      paymentKey: 'payment_key_123',
      orderId: 'TINY-order_123',
      amount: 50_000,
    })
  })

  it('shows approval failure without marking the client as paid', async () => {
    mocks.post.mockRejectedValue(new Error('provider unavailable'))
    render(
      <MemoryRouter initialEntries={[
        '/payment/toss/success?transactionId=42&paymentKey=payment_key_123&orderId=TINY-order_123&amount=50000',
      ]}>
        <TossPaymentSuccessPage />
      </MemoryRouter>,
    )

    expect(await screen.findByText('결제 확인 필요')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '승인 상태 다시 확인' })).toBeInTheDocument()
  })

  it('reports authentication failure but never calls confirm', async () => {
    mocks.post.mockResolvedValue({ data: null })
    sessionStorage.setItem('tiny-market:toss-pending-payment', JSON.stringify({
      orderId: 'TINY-order_123', transactionId: 42,
    }))
    render(
      <MemoryRouter initialEntries={['/payment/toss/fail?code=PAY_PROCESS_CANCELED&transactionId=42']}>
        <TossPaymentFailPage />
      </MemoryRouter>,
    )

    expect(screen.getByText('결제가 취소되었습니다')).toBeInTheDocument()
    await waitFor(() => expect(mocks.post).toHaveBeenCalledWith('/payments/toss/fail', {
      orderId: 'TINY-order_123',
      code: 'PAY_PROCESS_CANCELED',
    }))
    expect(mocks.post).not.toHaveBeenCalledWith('/payments/toss/confirm', expect.anything())
  })
})
