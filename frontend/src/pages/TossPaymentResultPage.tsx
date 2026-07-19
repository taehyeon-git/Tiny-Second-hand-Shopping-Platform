import { CheckCircle2, Clock3, XCircle } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { api, ensureCsrf, errorMessage } from '../lib/api'
import {
  clearPendingTossPayment,
  parseTossSuccess,
  readPendingTossPayment,
} from '../lib/tossPayments'
import type { PaymentResult } from '../types'

type ConfirmState = 'processing' | 'success' | 'failed'

export function TossPaymentSuccessPage() {
  const { search } = useLocation()
  const started = useRef(false)
  const [state, setState] = useState<ConfirmState>('processing')
  const [notice, setNotice] = useState('토스페이먼츠 승인 결과를 서버에서 검증하고 있습니다.')
  const [transactionId, setTransactionId] = useState<number | null>(null)

  const confirm = useCallback(async () => {
    setState('processing')
    setNotice('토스페이먼츠 승인 결과를 서버에서 검증하고 있습니다.')
    try {
      const result = parseTossSuccess(search)
      setTransactionId(result.transactionId)
      await ensureCsrf()
      const response = await api.post<PaymentResult>('/payments/toss/confirm', {
        paymentKey: result.paymentKey,
        orderId: result.orderId,
        amount: result.amount,
      })
      if (response.data.status !== 'PAID') throw new Error('결제가 완료 상태가 아닙니다.')
      clearPendingTossPayment()
      setState('success')
      setNotice('토스페이먼츠 TEST 결제가 승인되었습니다.')
    } catch (error) {
      setState('failed')
      setNotice(errorMessage(error, error instanceof Error ? error.message : '결제 승인을 확인하지 못했습니다.'))
    }
  }, [search])

  useEffect(() => {
    if (started.current) return
    started.current = true
    void confirm()
  }, [confirm])

  return (
    <div className="page-container payment-result-page">
      <section className="payment-result-card" aria-live="polite">
        {state === 'processing' && <Clock3 className="result-icon processing" />}
        {state === 'success' && <CheckCircle2 className="result-icon success" />}
        {state === 'failed' && <XCircle className="result-icon failed" />}
        <p className="eyebrow">TOSS PAYMENTS TEST</p>
        <h1>{state === 'processing' ? '결제 승인 확인 중' : state === 'success' ? '결제 완료' : '결제 확인 필요'}</h1>
        <p>{notice}</p>
        <div className="payment-result-actions">
          {state === 'failed' && <button className="button primary" onClick={() => void confirm()}>승인 상태 다시 확인</button>}
          {transactionId && <Link className="button secondary" to={`/transactions/${transactionId}`}>거래 화면으로 이동</Link>}
          {!transactionId && <Link className="button secondary" to="/purchases">구매 내역으로 이동</Link>}
        </div>
        <small>TEST 키 결제는 실제 금액이 출금되지 않습니다.</small>
      </section>
    </div>
  )
}

export function TossPaymentFailPage() {
  const { search } = useLocation()
  const reported = useRef(false)
  const params = new URLSearchParams(search)
  const pending = readPendingTossPayment()
  const code = (params.get('code') || 'PAYMENT_AUTH_FAILED').slice(0, 80)
  const orderId = params.get('orderId') || pending?.orderId || ''
  const queryTransactionId = Number(params.get('transactionId'))
  const transactionId = Number.isSafeInteger(queryTransactionId) && queryTransactionId > 0
    ? queryTransactionId
    : pending?.transactionId
  const canceled = code === 'PAY_PROCESS_CANCELED'

  useEffect(() => {
    if (reported.current || !/^[A-Za-z0-9_-]{6,64}$/.test(orderId)
      || !/^[A-Z0-9_]{2,80}$/.test(code)) return
    reported.current = true
    void ensureCsrf()
      .then(() => api.post('/payments/toss/fail', { orderId, code }))
      .finally(clearPendingTossPayment)
  }, [code, orderId])

  return (
    <div className="page-container payment-result-page">
      <section className="payment-result-card" aria-live="polite">
        <XCircle className="result-icon failed" />
        <p className="eyebrow">TOSS PAYMENTS TEST</p>
        <h1>{canceled ? '결제가 취소되었습니다' : '결제 인증에 실패했습니다'}</h1>
        <p>{canceled ? '결제창에서 결제를 취소했습니다. 다시 결제할 수 있습니다.' : '결제수단을 확인한 뒤 다시 시도해 주세요.'}</p>
        <code>{code}</code>
        <div className="payment-result-actions">
          <Link className="button primary" to={transactionId ? `/transactions/${transactionId}` : '/purchases'}>거래 화면으로 돌아가기</Link>
        </div>
        <small>실패 URL에서는 결제 승인 API를 호출하지 않습니다.</small>
      </section>
    </div>
  )
}
