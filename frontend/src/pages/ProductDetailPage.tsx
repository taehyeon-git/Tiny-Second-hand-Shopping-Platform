import {
  AlertTriangle,
  ChevronRight,
  Heart,
  MapPin,
  MessageCircle,
  PackageCheck,
  ShieldCheck,
  ShoppingBag,
  Truck,
  UserRound,
  X,
} from 'lucide-react'
import { FormEvent, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { Loading } from '../components/Loading'
import { StatusBadge } from '../components/StatusBadge'
import { api, ensureCsrf, errorMessage } from '../lib/api'
import { conditionLabel, dateTime, tradeLabel, won } from '../lib/format'
import { useAuth } from '../store/auth'
import type { ProductDetail, TradeMethod } from '../types'

export function ProductDetailPage() {
  const { productId } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const user = useAuth((state) => state.user)
  const [selected, setSelected] = useState(0)
  const [tradeMethod, setTradeMethod] = useState<TradeMethod>('DIRECT')
  const [reportOpen, setReportOpen] = useState(false)
  const [notice, setNotice] = useState('')

  const product = useQuery({
    queryKey: ['product', productId],
    queryFn: () => api.get<ProductDetail>(`/products/${productId}`).then((r) => r.data),
    enabled: Boolean(productId),
  })

  const favorite = useMutation({
    mutationFn: async () => {
      await ensureCsrf()
      if (product.data?.favorite) return api.delete(`/favorites/${productId}`)
      return api.post(`/favorites/${productId}`)
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['product', productId] }),
    onError: (error) => setNotice(errorMessage(error)),
  })

  const chat = useMutation({
    mutationFn: async () => {
      await ensureCsrf()
      return api.post<{ id: number }>('/chat/rooms', { productId: Number(productId) }).then((r) => r.data)
    },
    onSuccess: (room) => navigate(`/chat/${room.id}`),
    onError: (error) => setNotice(errorMessage(error)),
  })

  const purchase = useMutation({
    mutationFn: async () => {
      await ensureCsrf()
      return api.post<{ id: number }>('/transactions', {
        productId: Number(productId),
        tradeMethod: product.data?.tradeMethod === 'BOTH'
          ? tradeMethod
          : product.data?.tradeMethod ?? tradeMethod,
      }).then((r) => r.data)
    },
    onSuccess: (transaction) => navigate(`/transactions/${transaction.id}`),
    onError: (error) => setNotice(errorMessage(error)),
  })

  const report = useMutation({
    mutationFn: async (form: FormData) => {
      await ensureCsrf()
      const response = await api.post<{ id: number }>('/reports', {
        targetType: 'PRODUCT',
        targetId: Number(productId),
        reportType: form.get('reportType'),
        reason: form.get('reason'),
      })
      const evidence = form.get('evidence')
      if (evidence instanceof File && evidence.size > 0) {
        const body = new FormData()
        body.append('file', evidence)
        await api.post(`/reports/${response.data.id}/attachments`, body)
      }
      return response
    },
    onSuccess: () => {
      setReportOpen(false)
      setNotice('신고가 접수되었습니다. 운영팀이 확인 후 알려드릴게요.')
    },
    onError: (error) => setNotice(errorMessage(error)),
  })

  function requireLogin(action: () => void) {
    if (!user) {
      navigate('/login', { state: { from: `/products/${productId}` } })
      return
    }
    action()
  }

  if (product.isLoading) return <Loading label="상품 정보를 불러오는 중" />
  if (!product.data) {
    return (
      <div className="page-container narrow">
        <div className="empty-state">
          <ShoppingBag />
          <h2>상품을 찾을 수 없어요</h2>
          <p>판매자가 내렸거나 운영 정책에 따라 숨겨진 상품일 수 있습니다.</p>
          <Link className="button primary" to="/products">다른 상품 보기</Link>
        </div>
      </div>
    )
  }

  const item = product.data
  const owner = user?.id === item.sellerId
  const canBuy = item.saleStatus === 'ON_SALE' && !owner
  const activeImage = item.images[selected]?.imageUrl

  return (
    <div className="page-container product-detail-page">
      <nav className="breadcrumbs" aria-label="현재 위치">
        <Link to="/products">전체 상품</Link><ChevronRight size={15} />
        <Link to={`/products?categoryId=${item.categoryId}`}>{item.categoryName}</Link><ChevronRight size={15} />
        <span>{item.title}</span>
      </nav>

      {notice && (
        <div className="inline-notice" role="status">
          <ShieldCheck size={18} /> {notice}
          <button aria-label="알림 닫기" onClick={() => setNotice('')}><X size={17} /></button>
        </div>
      )}

      <div className="product-detail-grid">
        <section className="gallery" aria-label="상품 이미지">
          <div className="main-image">
            {activeImage ? (
              <img src={activeImage} alt={`${item.title} 상품 이미지 ${selected + 1}`} />
            ) : (
              <div className="image-placeholder large"><span>다시</span></div>
            )}
          </div>
          {item.images.length > 1 && (
            <div className="thumbnail-list">
              {item.images.map((image, index) => (
                <button
                  key={image.id}
                  className={index === selected ? 'selected' : ''}
                  onClick={() => setSelected(index)}
                  aria-label={`${index + 1}번째 이미지 보기`}
                >
                  <img src={image.thumbnailUrl || image.imageUrl} alt="" />
                </button>
              ))}
            </div>
          )}
        </section>

        <section className="product-info">
          <div className="product-info-top">
            <StatusBadge status={item.saleStatus} />
            <span>{conditionLabel(item.condition)}</span>
          </div>
          <h1>{item.title}</h1>
          <strong className="detail-price">{won(item.price)}</strong>
          <div className="detail-meta">
            <span><MapPin size={17} /> {item.region}</span>
            <span>조회 {item.viewCount}</span>
            <span>찜 {item.favoriteCount}</span>
            <span>{dateTime(item.createdAt)}</span>
          </div>

          <Link className="seller-card" to={`/users/${item.sellerId}`}>
            <span className="avatar"><UserRound /></span>
            <span><small>판매자</small><strong>{item.sellerNickname}</strong></span>
            <span className="seller-verified"><ShieldCheck size={16} /> 안전 거래</span>
            <ChevronRight size={18} />
          </Link>

          <div className="trade-summary">
            <div><span><PackageCheck /></span><p><small>상품 상태</small><strong>{conditionLabel(item.condition)}</strong></p></div>
            <div><span><Truck /></span><p><small>거래 방식</small><strong>{tradeLabel(item.tradeMethod)}</strong></p></div>
          </div>

          {item.tradeMethod === 'BOTH' && canBuy && (
            <fieldset className="method-choice">
              <legend>원하는 거래 방식</legend>
              <label className={tradeMethod === 'DIRECT' ? 'selected' : ''}>
                <input type="radio" checked={tradeMethod === 'DIRECT'} onChange={() => setTradeMethod('DIRECT')} />
                직거래
              </label>
              <label className={tradeMethod === 'SHIPPING' ? 'selected' : ''}>
                <input type="radio" checked={tradeMethod === 'SHIPPING'} onChange={() => setTradeMethod('SHIPPING')} />
                택배 거래
              </label>
            </fieldset>
          )}

          <div className="product-actions">
            {owner ? (
              <Link className="button primary wide" to={`/products/${item.id}/edit`}>상품 정보 수정</Link>
            ) : (
              <>
                <button
                  className={item.favorite ? 'button favorite active' : 'button favorite'}
                  aria-pressed={item.favorite}
                  onClick={() => requireLogin(() => favorite.mutate())}
                >
                  <Heart size={20} fill={item.favorite ? 'currentColor' : 'none'} />
                  {item.favorite ? '찜했어요' : '찜하기'}
                </button>
                <button className="button secondary" onClick={() => requireLogin(() => chat.mutate())}>
                  <MessageCircle size={19} /> 채팅하기
                </button>
                <button
                  className="button primary"
                  disabled={!canBuy || purchase.isPending}
                  onClick={() => requireLogin(() => {
                    if (window.confirm(`${won(item.price)}에 구매 요청을 보낼까요?`)) purchase.mutate()
                  })}
                >
                  {item.saleStatus === 'ON_SALE' ? '구매 요청' : '거래 불가'}
                </button>
              </>
            )}
          </div>
          <div className="safe-payment-note">
            <ShieldCheck size={20} />
            <p><strong>안전 결제로 보호받으세요</strong><span>결제 금액은 상품 가격과 서버에서 다시 확인합니다.</span></p>
          </div>
        </section>
      </div>

      <div className="product-detail-lower">
        <article className="product-description">
          <h2>상품 설명</h2>
          <p>{item.description}</p>
        </article>
        <aside className="detail-safety">
          <h3><AlertTriangle size={18} /> 거래 전 확인해 주세요</h3>
          <ul>
            <li>외부 메신저나 직접 송금을 유도하면 거래를 멈추세요.</li>
            <li>직거래 장소는 거래 당사자에게만 공유됩니다.</li>
            <li>상품 설명과 다른 점이 있으면 증거와 함께 신고할 수 있습니다.</li>
          </ul>
          {!owner && (
            <button className="text-button danger" onClick={() => requireLogin(() => setReportOpen(true))}>
              이 상품 신고하기
            </button>
          )}
        </aside>
      </div>

      {reportOpen && (
        <div className="modal-backdrop" role="presentation" onMouseDown={() => setReportOpen(false)}>
          <form
            className="modal"
            aria-label="상품 신고"
            onMouseDown={(event) => event.stopPropagation()}
            onSubmit={(event: FormEvent<HTMLFormElement>) => {
              event.preventDefault()
              report.mutate(new FormData(event.currentTarget))
            }}
          >
            <div className="modal-title"><h2>상품 신고</h2><button type="button" onClick={() => setReportOpen(false)}><X /></button></div>
            <p>운영팀이 상품과 이전 신고 이력을 함께 검토합니다.</p>
            <label>신고 유형
              <select name="reportType" required>
                <option value="FRAUD_SUSPECTED">사기 의심</option>
                <option value="FALSE_LISTING">허위 정보</option>
                <option value="PROHIBITED_ITEM">판매 금지 물품</option>
                <option value="INAPPROPRIATE_IMAGE">부적절한 이미지</option>
                <option value="OTHER">기타</option>
              </select>
            </label>
            <label>상세 사유
              <textarea name="reason" minLength={10} maxLength={2000} required placeholder="확인이 필요한 내용을 구체적으로 적어 주세요." />
            </label>
            <label>증거 이미지 <span className="optional">선택</span>
              <input type="file" name="evidence" accept="image/jpeg,image/png" />
            </label>
            <button className="button danger-button wide" disabled={report.isPending}>신고 접수</button>
          </form>
        </div>
      )}
    </div>
  )
}
