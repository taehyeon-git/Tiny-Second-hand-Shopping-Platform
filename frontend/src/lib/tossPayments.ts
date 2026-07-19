import type { TossPaymentPreparation } from '../types'

const SDK_URL = 'https://js.tosspayments.com/v2/standard'
const PENDING_KEY = 'tiny-market:toss-pending-payment'

type TossPaymentInstance = {
  requestPayment: (request: {
    method: 'CARD'
    amount: { currency: 'KRW'; value: number }
    orderId: string
    orderName: string
    successUrl: string
    failUrl: string
  }) => Promise<void>
}

type TossPaymentsSdk = {
  payment: (options: { customerKey: string }) => TossPaymentInstance
}

declare global {
  interface Window {
    TossPayments?: (clientKey: string) => TossPaymentsSdk
  }
}

let sdkPromise: Promise<(clientKey: string) => TossPaymentsSdk> | null = null

export async function requestTossPayment(preparation: TossPaymentPreparation) {
  validatePreparation(preparation)
  const buildClientKey = import.meta.env.VITE_TOSS_CLIENT_KEY?.trim()
  if (buildClientKey && buildClientKey !== preparation.clientKey) {
    throw new Error('프론트엔드와 서버의 토스 테스트 클라이언트 키가 일치하지 않습니다.')
  }
  const initialize = await loadTossSdk()
  savePendingTossPayment(preparation)
  const payment = initialize(preparation.clientKey).payment({ customerKey: preparation.customerKey })
  await payment.requestPayment({
    method: 'CARD',
    amount: { currency: 'KRW', value: preparation.amount },
    orderId: preparation.orderId,
    orderName: preparation.orderName,
    successUrl: preparation.successUrl,
    failUrl: preparation.failUrl,
  })
}

export function parseTossSuccess(search: string) {
  const params = new URLSearchParams(search)
  const paymentKey = params.get('paymentKey') || ''
  const orderId = params.get('orderId') || ''
  const amount = Number(params.get('amount'))
  const transactionId = Number(params.get('transactionId'))
  if (!paymentKey || paymentKey.length > 200
    || !/^[A-Za-z0-9_-]{6,64}$/.test(orderId)
    || !Number.isSafeInteger(amount) || amount <= 0
    || !Number.isSafeInteger(transactionId) || transactionId <= 0) {
    throw new Error('결제 승인 정보가 올바르지 않습니다.')
  }
  return { paymentKey, orderId, amount, transactionId }
}

export function readPendingTossPayment() {
  try {
    const raw = sessionStorage.getItem(PENDING_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw) as { orderId?: string; transactionId?: number }
    if (!parsed.orderId || !/^[A-Za-z0-9_-]{6,64}$/.test(parsed.orderId)
      || !Number.isSafeInteger(parsed.transactionId) || Number(parsed.transactionId) <= 0) {
      return null
    }
    return { orderId: parsed.orderId, transactionId: Number(parsed.transactionId) }
  } catch {
    return null
  }
}

export function clearPendingTossPayment() {
  sessionStorage.removeItem(PENDING_KEY)
}

function savePendingTossPayment(preparation: TossPaymentPreparation) {
  sessionStorage.setItem(PENDING_KEY, JSON.stringify({
    orderId: preparation.orderId,
    transactionId: preparation.transactionId,
  }))
}

function validatePreparation(preparation: TossPaymentPreparation) {
  if (!preparation.clientKey.startsWith('test_ck_')
    || !/^[A-Za-z0-9_-]{6,64}$/.test(preparation.orderId)
    || !preparation.customerKey.includes('_')
    || preparation.currency !== 'KRW'
    || !Number.isSafeInteger(preparation.amount)
    || preparation.amount <= 0) {
    throw new Error('서버에서 받은 토스 테스트 결제 정보가 올바르지 않습니다.')
  }
}

function loadTossSdk(): Promise<(clientKey: string) => TossPaymentsSdk> {
  if (window.TossPayments) return Promise.resolve(window.TossPayments)
  if (sdkPromise) return sdkPromise
  sdkPromise = new Promise<(clientKey: string) => TossPaymentsSdk>((resolve, reject) => {
    const script = document.createElement('script')
    script.src = SDK_URL
    script.async = true
    script.onload = () => {
      if (window.TossPayments) resolve(window.TossPayments)
      else reject(new Error('토스페이먼츠 SDK를 초기화하지 못했습니다.'))
    }
    script.onerror = () => reject(new Error('토스페이먼츠 SDK를 불러오지 못했습니다.'))
    document.head.appendChild(script)
  }).catch((error) => {
    sdkPromise = null
    throw error
  })
  return sdkPromise
}
