import {
  ArrowLeft,
  Check,
  CircleDollarSign,
  Clock3,
  MapPin,
  PackageCheck,
  ShieldAlert,
  Star,
  Truck,
  XCircle,
} from 'lucide-react'
import axios from 'axios'
import { FormEvent, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useParams } from 'react-router-dom'
import { Loading } from '../components/Loading'
import { StatusBadge } from '../components/StatusBadge'
import { api, ensureCsrf, errorMessage } from '../lib/api'
import { dateTime, statusLabel, tradeLabel, won } from '../lib/format'
import { requestTossPayment } from '../lib/tossPayments'
import { useAuth } from '../store/auth'
import type { Delivery, DirectSchedule, PaymentProviderConfig, TossPaymentPreparation, Trade } from '../types'

type Action = 'address' | 'ship' | 'schedule' | 'review' | 'cancel' | 'dispute' | null

export function TransactionPage() {
  const { transactionId } = useParams()
  const user = useAuth((state) => state.user)!
  const queryClient = useQueryClient()
  const [action, setAction] = useState<Action>(null)
  const [notice, setNotice] = useState('')
  const paymentConfig = useQuery({
    queryKey: ['payment-provider-config'],
    queryFn: () => api.get<PaymentProviderConfig>('/payments/config').then((r) => r.data),
    staleTime: 60_000,
  })
  const trade = useQuery({
    queryKey: ['transaction', transactionId],
    queryFn: () => api.get<Trade>(`/transactions/${transactionId}`).then((r) => r.data),
  })
  const delivery = useQuery({
    queryKey: ['delivery', transactionId],
    queryFn: async () => {
      try {
        return (await api.get<Delivery>(`/deliveries/transactions/${transactionId}`)).data
      } catch (error) {
        if (axios.isAxiosError(error) && error.response?.status === 404) return null
        throw error
      }
    },
    enabled: Boolean(trade.data && trade.data.tradeMethod === 'SHIPPING'),
    retry: false,
  })
  const schedules = useQuery({
    queryKey: ['direct-schedules', transactionId],
    queryFn: () => api.get<DirectSchedule[]>(`/deliveries/transactions/${transactionId}/direct-schedules`).then((r) => r.data),
    enabled: Boolean(trade.data && trade.data.tradeMethod === 'DIRECT'),
    retry: false,
  })
  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: ['transaction', transactionId] })
    void queryClient.invalidateQueries({ queryKey: ['transactions'] })
    void queryClient.invalidateQueries({ queryKey: ['delivery', transactionId] })
    void queryClient.invalidateQueries({ queryKey: ['direct-schedules', transactionId] })
  }

  const simpleAction = useMutation({
    mutationFn: async ({ endpoint, body }: { endpoint: string; body?: unknown }) => {
      await ensureCsrf()
      return api.post(endpoint, body)
    },
    onSuccess: (response, variables) => {
      if (variables.endpoint.endsWith('/address')) {
        queryClient.setQueryData(['delivery', transactionId], response.data as Delivery)
      }
      setAction(null)
      setNotice('처리가 완료되었습니다.')
      refresh()
    },
    onError: (error) => setNotice(errorMessage(error)),
  })
  const pay = useMutation({
    mutationFn: async () => {
      if (trade.data?.tradeMethod === 'SHIPPING' && !delivery.data) {
        throw new Error('배송지를 먼저 등록한 후 결제해 주세요.')
      }
      await ensureCsrf()
      if (paymentConfig.data?.provider === 'toss-test') {
        const response = await api.post<TossPaymentPreparation>('/payments/toss/prepare', {
          transactionId: Number(transactionId),
        })
        await requestTossPayment(response.data)
        return 'toss-test' as const
      }
      if (paymentConfig.data?.provider !== 'mock') {
        throw new Error('결제 Provider 설정을 확인하지 못했습니다.')
      }
      const key = `pay-${transactionId}-${crypto.randomUUID()}`
      await api.post(
        `/payments/transactions/${transactionId}`,
        { amount: trade.data?.agreedPrice },
        { headers: { 'Idempotency-Key': key } },
      )
      return 'mock' as const
    },
    onSuccess: (providerName) => {
      setNotice(providerName === 'mock'
        ? 'Mock 결제가 안전하게 승인되었습니다.'
        : '토스페이먼츠 결제창 인증 결과를 기다리고 있습니다.')
      if (providerName === 'mock') refresh()
    },
    onError: (error) => setNotice(errorMessage(error)),
  })

  if (trade.isLoading) return <Loading label="거래 정보를 불러오는 중" />
  if (!trade.data) return <div className="page-container">거래를 찾을 수 없습니다.</div>
  const item = trade.data
  const buyer = item.buyerId === user.id
  const seller = item.sellerId === user.id

  function endpoint(suffix: string) {
    return `/transactions/${item.id}${suffix}`
  }

  function submitModal(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    if (action === 'address') {
      simpleAction.mutate({ endpoint: `/deliveries/transactions/${item.id}/address`, body: Object.fromEntries(data) })
    } else if (action === 'ship') {
      simpleAction.mutate({ endpoint: `/deliveries/transactions/${item.id}/ship`, body: Object.fromEntries(data) })
    } else if (action === 'schedule') {
      const meeting = String(data.get('meetingAt'))
      simpleAction.mutate({
        endpoint: `/deliveries/transactions/${item.id}/direct-schedules`,
        body: { location: data.get('location'), meetingAt: new Date(meeting).toISOString() },
      })
    } else if (action === 'review') {
      simpleAction.mutate({ endpoint: '/reviews', body: { transactionId: item.id, rating: Number(data.get('rating')), content: data.get('content') } })
    } else if (action === 'cancel') {
      simpleAction.mutate({ endpoint: endpoint('/cancel'), body: { reason: data.get('reason') } })
    } else if (action === 'dispute') {
      simpleAction.mutate({ endpoint: '/disputes', body: { transactionId: item.id, reason: data.get('reason') } })
    }
  }

  const buttons: React.ReactNode[] = []
  if (seller && item.status === 'REQUESTED') {
    buttons.push(<button key="accept" className="button primary" onClick={() => simpleAction.mutate({ endpoint: endpoint('/accept') })}><Check /> 구매 요청 수락</button>)
    buttons.push(<button key="reject" className="button secondary" onClick={() => {
      const reason = window.prompt('거절 사유를 입력해 주세요.') || '판매자 사정으로 거래가 어렵습니다.'
      simpleAction.mutate({ endpoint: endpoint('/reject'), body: { reason } })
    }}><XCircle /> 거절</button>)
  }
  if (buyer && item.status === 'PAYMENT_PENDING') {
    if (item.tradeMethod === 'SHIPPING') {
      buttons.push(delivery.data
        ? <button key="address-edit" className="button secondary" onClick={() => setAction('address')}><MapPin /> 배송지 수정</button>
        : <button key="address" className="button secondary" disabled={delivery.isLoading} onClick={() => setAction('address')}><MapPin /> 배송지 등록</button>)
    }
    const addressRequired = item.tradeMethod === 'SHIPPING' && !delivery.data
    const tossTest = paymentConfig.data?.provider === 'toss-test'
    buttons.push(<button key="pay" className="button primary" disabled={pay.isPending || paymentConfig.isLoading || paymentConfig.isError || delivery.isLoading || addressRequired} onClick={() => {
      if (tossTest || window.confirm(`${won(item.agreedPrice)}을 Mock 결제로 승인할까요?`)) pay.mutate()
    }} title={addressRequired ? '배송지를 먼저 등록해 주세요.' : paymentConfig.isError ? '결제 설정을 불러오지 못했습니다.' : undefined}><CircleDollarSign /> {pay.isPending ? '결제창 여는 중…' : tossTest ? '토스 TEST 결제' : 'Mock 안전 결제'}</button>)
  }
  if (seller && item.status === 'PAID' && item.tradeMethod === 'SHIPPING') {
    buttons.push(<button key="ship" className="button primary" onClick={() => setAction('ship')}><Truck /> 송장 등록·발송</button>)
  }
  if (item.status === 'PAID' && item.tradeMethod === 'DIRECT') {
    buttons.push(<button key="schedule" className="button primary" onClick={() => setAction('schedule')}><MapPin /> 직거래 일정 제안</button>)
  }
  if (buyer && item.status === 'SHIPPED') {
    buttons.push(<button key="delivered" className="button secondary" onClick={() => simpleAction.mutate({ endpoint: `/deliveries/transactions/${item.id}/delivered` })}><PackageCheck /> 상품 수령</button>)
  }
  if (buyer && ['DELIVERED', 'DIRECT_MEETING_PENDING'].includes(item.status)) {
    buttons.push(<button key="confirm" className="button primary" onClick={() => {
      if (window.confirm('상품 상태를 확인했고 구매를 확정할까요?')) simpleAction.mutate({ endpoint: `/deliveries/transactions/${item.id}/confirm` })
    }}><Check /> 구매 확정</button>)
  }
  if (item.status === 'COMPLETED') {
    buttons.push(<button key="review" className="button primary" onClick={() => setAction('review')}><Star /> 후기 작성</button>)
  }
  if (['REQUESTED', 'ACCEPTED', 'PAYMENT_PENDING', 'PAID', 'PREPARING_SHIPMENT'].includes(item.status)) {
    buttons.push(<button key="cancel" className="button ghost danger" onClick={() => setAction('cancel')}>거래 취소 요청</button>)
  }
  if (['PAID', 'PREPARING_SHIPMENT', 'SHIPPED', 'DELIVERED', 'DIRECT_MEETING_PENDING'].includes(item.status)) {
    buttons.push(<button key="dispute" className="button ghost danger" onClick={() => setAction('dispute')}><ShieldAlert /> 분쟁 신청</button>)
  }

  return (
    <div className="page-container transaction-page">
      <Link className="back-link dark" to="/transactions"><ArrowLeft /> 거래 내역</Link>
      <header className="transaction-header">
        <div><p className="eyebrow">TRANSACTION #{item.id}</p><h1>{item.productTitle}</h1><p>{item.buyerNickname} 구매 · {item.sellerNickname} 판매</p></div>
        <div><StatusBadge status={item.status} /><strong>{won(item.agreedPrice)}</strong><span>{tradeLabel(item.tradeMethod)}</span></div>
      </header>
      {notice && <div className="inline-notice" role="status">{notice}<button onClick={() => setNotice('')}>×</button></div>}

      <div className="transaction-layout">
        <section className="transaction-timeline">
          <h2>거래 진행 상황</h2>
          {item.history.map((history, index) => (
            <div className={index === item.history.length - 1 ? 'timeline-item current' : 'timeline-item'} key={`${history.to}-${index}`}>
              <span>{index === item.history.length - 1 ? <Clock3 /> : <Check />}</span>
              <div><strong>{statusLabel(history.to)}</strong><p>{history.reason || '상태가 변경되었습니다.'}</p><small>{dateTime(history.createdAt)}</small></div>
            </div>
          ))}
        </section>
        <aside className="transaction-summary">
          <h2>결제·거래 정보</h2>
          <dl>
            <div><dt>상품 금액</dt><dd>{won(item.agreedPrice)}</dd></div>
            <div><dt>거래 방식</dt><dd>{tradeLabel(item.tradeMethod)}</dd></div>
            <div><dt>구매자</dt><dd>{item.buyerNickname}</dd></div>
            <div><dt>판매자</dt><dd>{item.sellerNickname}</dd></div>
          </dl>
          {item.tradeMethod === 'SHIPPING' && (
            <div className={delivery.data ? 'delivery-summary ready' : 'delivery-summary'}>
              <strong>{delivery.data ? '배송지 등록 완료' : '배송지 등록 필요'}</strong>
              {delivery.data?.address ? (
                <p>
                  {delivery.data.recipientName} · {delivery.data.maskedPhone}<br />
                  ({delivery.data.postalCode}) {delivery.data.address} {delivery.data.detailAddress || ''}
                </p>
              ) : delivery.data && seller ? (
                <p>결제 완료 후 발송에 필요한 배송 정보가 표시됩니다.</p>
              ) : (
                <p>구매자가 배송지를 등록해야 결제를 진행할 수 있습니다.</p>
              )}
            </div>
          )}
          {item.tradeMethod === 'DIRECT' && (
            <div className={schedules.data?.length ? 'delivery-summary ready' : 'delivery-summary'}>
              <strong>직거래 일정</strong>
              {schedules.isLoading ? <p>일정을 불러오는 중입니다.</p> : schedules.isError ? <p className="field-error">일정을 불러오지 못했습니다.</p> : schedules.data?.length ? schedules.data.map((schedule) => (
                <div key={schedule.id} className="direct-schedule-item">
                  <p>{dateTime(schedule.meetingAt)}<br />{schedule.location || '거래 완료로 장소가 숨겨졌습니다.'}</p>
                  <StatusBadge status={schedule.status} />
                  {schedule.status === 'PROPOSED' && schedule.proposerId !== user.id && item.status === 'PAID' && (
                    <button className="button secondary small" onClick={() => simpleAction.mutate({ endpoint: `/deliveries/direct-schedules/${schedule.id}/accept` })}>일정 수락</button>
                  )}
                </div>
              )) : <p>아직 제안된 일정이 없습니다.</p>}
            </div>
          )}
          <div className="transaction-actions">{buttons}</div>
          {buyer && item.status === 'PAYMENT_PENDING' && paymentConfig.data && (
            <div className="payment-provider-box">
              <p className="payment-provider-label">
                현재 결제: {paymentConfig.data.provider === 'toss-test' ? '토스페이먼츠 테스트 결제' : 'Mock 결제'}
                <span>TEST</span>
              </p>
              {paymentConfig.data.provider === 'toss-test' && <p>실제 금액이 청구되지 않습니다. 실제 카드정보나 개인정보를 입력하지 마세요.</p>}
            </div>
          )}
          <p className="safe-payment-note"><ShieldAlert /> 결제수단의 카드번호와 CVC는 다시마켓에 저장되지 않습니다.</p>
        </aside>
      </div>

      {action && (
        <div className="modal-backdrop" onMouseDown={() => setAction(null)}>
          <form className="modal" onSubmit={submitModal} onMouseDown={(e) => e.stopPropagation()}>
            <div className="modal-title"><h2>{modalTitle(action)}</h2><button type="button" onClick={() => setAction(null)}>×</button></div>
            {action === 'address' && <>
              <label>받는 분<input name="recipientName" defaultValue={delivery.data?.recipientName} maxLength={100} required /></label>
              <label>연락처<input name="phone" pattern="[0-9+ -]{8,20}" required placeholder="수정 시 다시 입력해 주세요." /></label>
              <label>우편번호<input name="postalCode" defaultValue={delivery.data?.postalCode} pattern="[0-9-]{5,10}" required /></label>
              <label>주소<input name="address" defaultValue={delivery.data?.address} maxLength={300} required /></label>
              <label>상세 주소<input name="detailAddress" defaultValue={delivery.data?.detailAddress} maxLength={200} /></label>
            </>}
            {action === 'ship' && <>
              <label>택배사<input name="courier" maxLength={80} required placeholder="예: 우체국택배" /></label>
              <label>송장번호<input name="trackingNumber" pattern="[A-Za-z0-9-]{6,40}" required /></label>
            </>}
            {action === 'schedule' && <>
              <label>만날 장소<input name="location" minLength={2} maxLength={300} required /></label>
              <label>약속 시간<input name="meetingAt" type="datetime-local" required /></label>
            </>}
            {action === 'review' && <>
              <label>별점<select name="rating" defaultValue="5">{[5, 4, 3, 2, 1].map((value) => <option key={value} value={value}>{'★'.repeat(value)} {value}점</option>)}</select></label>
              <label>거래 후기<textarea name="content" minLength={2} maxLength={1000} required /></label>
            </>}
            {(action === 'cancel' || action === 'dispute') && <label>상세 사유<textarea name="reason" minLength={10} maxLength={2000} required /></label>}
            <button className="button primary wide" disabled={simpleAction.isPending}>확인하고 진행</button>
          </form>
        </div>
      )}
    </div>
  )
}

function modalTitle(action: Exclude<Action, null>) {
  return {
    address: '배송지 등록',
    ship: '배송 정보 입력',
    schedule: '직거래 일정 제안',
    review: '거래 후기 작성',
    cancel: '거래 취소 요청',
    dispute: '분쟁 신청',
  }[action]
}
