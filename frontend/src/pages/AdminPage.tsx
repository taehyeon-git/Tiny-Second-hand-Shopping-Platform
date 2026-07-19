import {
  Activity,
  BellRing,
  BookOpenCheck,
  Boxes,
  FileClock,
  Gauge,
  KeyRound,
  Search,
  ShieldAlert,
  UserCog,
} from 'lucide-react'
import { FormEvent, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useSearchParams } from 'react-router-dom'
import { Loading } from '../components/Loading'
import { StatusBadge } from '../components/StatusBadge'
import { api, ensureCsrf, errorMessage } from '../lib/api'
import { dateTime, won } from '../lib/format'
import type { Page } from '../types'

type Tab = 'dashboard' | 'users' | 'products' | 'reports' | 'transactions' | 'payments' | 'disputes' | 'reviews' | 'public-chat' | 'keywords' | 'announcements' | 'audit'

const tabItems: Array<[Tab, string, React.ReactNode]> = [
  ['dashboard', '운영 현황', <Gauge />],
  ['users', '사용자 관리', <UserCog />],
  ['products', '상품 관리', <Boxes />],
  ['reports', '신고 관리', <ShieldAlert />],
  ['transactions', '거래 관리', <Activity />],
  ['payments', '결제·환불', <FileClock />],
  ['disputes', '분쟁 관리', <ShieldAlert />],
  ['reviews', '후기 관리', <UserCog />],
  ['public-chat', '공개 채팅', <BellRing />],
  ['keywords', '금지 키워드', <KeyRound />],
  ['announcements', '공지사항', <BellRing />],
  ['audit', '감사 로그', <FileClock />],
]

export function AdminPage() {
  const [params, setParams] = useSearchParams()
  const tab = (params.get('tab') as Tab) || 'dashboard'
  return (
    <div className="admin-page">
      <aside className="admin-sidebar">
        <div className="admin-brand"><span><BookOpenCheck /></span><p><strong>다시마켓 운영</strong><small>ADMIN CONSOLE</small></p></div>
        <nav>{tabItems.map(([value, label, icon]) => (
          <button className={tab === value ? 'active' : ''} key={value} onClick={() => setParams({ tab: value })}>{icon}{label}</button>
        ))}</nav>
        <div className="admin-security"><ShieldAlert /><p><strong>모든 작업은 기록됩니다</strong><small>제재와 상태 변경에는 사유가 필요합니다.</small></p></div>
      </aside>
      <section className="admin-content">
        <header><div><p className="eyebrow">ADMINISTRATION</p><h1>{tabItems.find(([value]) => value === tab)?.[1]}</h1></div><span className="system-healthy"><i /> 시스템 정상</span></header>
        {tab === 'dashboard' && <Dashboard />}
        {tab === 'users' && <Users />}
        {tab === 'products' && <Products />}
        {tab === 'reports' && <Reports />}
        {tab === 'transactions' && <Transactions />}
        {tab === 'payments' && <Payments />}
        {tab === 'disputes' && <Disputes />}
        {tab === 'reviews' && <Reviews />}
        {tab === 'public-chat' && <PublicChatAdmin />}
        {tab === 'keywords' && <Keywords />}
        {tab === 'announcements' && <Announcements />}
        {tab === 'audit' && <AuditLogs />}
      </section>
    </div>
  )
}

interface DashboardData {
  totalUsers: number
  activeUsers: number
  suspendedUsers: number
  totalProducts: number
  onSaleProducts: number
  soldProducts: number
  requestedTrades: number
  completedTrades: number
  paidPayments: number
  failedPayments: number
  totalReports: number
  pendingReports: number
}

function Dashboard() {
  const stats = useQuery({
    queryKey: ['admin-dashboard'],
    queryFn: () => api.get<DashboardData>('/admin/dashboard').then((r) => r.data),
  })
  if (stats.isLoading) return <Loading />
  if (stats.isError || !stats.data) return <AdminLoadError retry={() => stats.refetch()} />
  const data = stats.data
  return (
    <>
      <div className="admin-stat-grid">
        <Stat icon={<UserCog />} label="전체 사용자" value={data.totalUsers} detail={`활성 ${data.activeUsers} · 제한 ${data.suspendedUsers}`} />
        <Stat icon={<Boxes />} label="전체 상품" value={data.totalProducts} detail={`판매 중 ${data.onSaleProducts} · 완료 ${data.soldProducts}`} />
        <Stat icon={<Activity />} label="완료 거래" value={data.completedTrades} detail={`대기 요청 ${data.requestedTrades}`} />
        <Stat icon={<ShieldAlert />} label="미처리 신고" value={data.pendingReports} detail={`누적 ${data.totalReports}건`} danger={data.pendingReports > 0} />
      </div>
      <div className="admin-panels">
        <section><h2>결제 상태</h2><div className="metric-bars">
          <div><p><span>성공</span><strong>{data.paidPayments}</strong></p><i><b style={{ width: `${data.paidPayments ? 90 : 0}%` }} /></i></div>
          <div><p><span>실패</span><strong>{data.failedPayments}</strong></p><i><b className="danger" style={{ width: `${data.failedPayments ? 18 : 0}%` }} /></i></div>
        </div></section>
        <section className="admin-guide"><h2>운영 원칙</h2><ul><li>신고 횟수만으로 영구 제재하지 않습니다.</li><li>개인정보 조회와 상태 변경은 감사 로그로 남깁니다.</li><li>위험 점수는 검토 우선순위에만 사용합니다.</li></ul></section>
      </div>
    </>
  )
}

function Stat({ icon, label, value, detail, danger }: { icon: React.ReactNode; label: string; value: number; detail: string; danger?: boolean }) {
  return <article className={danger ? 'danger' : ''}><span>{icon}</span><p><small>{label}</small><strong>{value.toLocaleString()}</strong><em>{detail}</em></p></article>
}

interface UserSummary {
  id: number
  email: string
  loginId: string
  nickname: string
  role: string
  status: string
  lastLoginAt?: string
  createdAt: string
}

function Users() {
  const queryClient = useQueryClient()
  const [query, setQuery] = useState('')
  const [page, setPage] = useState(0)
  const users = useQuery({
    queryKey: ['admin-users', query, page],
    queryFn: () => api.get<Page<UserSummary>>('/admin/users', { params: { query, page, size: 20 } }).then((r) => r.data),
  })
  const sanction = useMutation({
    mutationFn: async ({ id, action }: { id: number; action: string }) => {
      const reason = window.prompt('처리 사유를 5자 이상 입력해 주세요.')
      if (!reason || reason.length < 5) throw new Error('처리 사유가 필요합니다.')
      await ensureCsrf()
      return api.post(`/admin/users/${id}/sanctions`, { action, reason })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin-users'] }),
  })
  if (users.isLoading) return <Loading />
  if (users.isError || !users.data) return <AdminLoadError retry={() => users.refetch()} />
  return (
    <div className="admin-table-wrap">
      <div className="admin-toolbar"><form onSubmit={(event) => { event.preventDefault(); const value = String(new FormData(event.currentTarget).get('query') || '').trim(); setPage(0); setQuery(value) }}><Search /><input name="query" defaultValue={query} placeholder="이메일·아이디·닉네임 검색" /><button className="button small secondary">검색</button></form><span>총 {users.data.totalElements}명</span></div>
      <table><thead><tr><th>사용자</th><th>역할</th><th>상태</th><th>최근 로그인</th><th>관리</th></tr></thead>
        <tbody>{users.data.content.map((user) => <tr key={user.id}>
          <td><strong>{user.nickname}</strong><small>{user.email} · {user.loginId}</small></td><td>{user.role}</td><td><StatusBadge status={user.status} /></td><td>{dateTime(user.lastLoginAt)}</td>
          <td><select aria-label="사용자 제재" defaultValue="" onChange={(e) => { if (e.target.value) sanction.mutate({ id: user.id, action: e.target.value }); e.target.value = '' }}>
            <option value="">작업 선택</option><option value="WARN">경고</option><option value="SUSPEND">일시 정지</option><option value="BAN">영구 정지</option><option value="ACTIVATE">정지 해제</option>
          </select></td>
        </tr>)}</tbody>
      </table>
      <PageControls page={users.data.number} totalPages={users.data.totalPages} onPage={setPage} />
      {sanction.isError && <p className="field-error">{errorMessage(sanction.error)}</p>}
    </div>
  )
}

interface AdminProduct {
  id: number
  title: string
  sellerNickname: string
  price: number
  saleStatus: string
  hiddenReason?: string
  createdAt: string
}

function Products() {
  const queryClient = useQueryClient()
  const [query, setQuery] = useState('')
  const [page, setPage] = useState(0)
  const products = useQuery({
    queryKey: ['admin-products', query, page],
    queryFn: () => api.get<Page<AdminProduct>>('/admin/products', { params: { query, page, size: 20 } }).then((r) => r.data),
  })
  const moderate = useMutation({
    mutationFn: async ({ id, action }: { id: number; action: string }) => {
      const reason = window.prompt('관리 사유를 5자 이상 입력해 주세요.')
      if (!reason || reason.length < 5) throw new Error('관리 사유가 필요합니다.')
      await ensureCsrf()
      return api.post(`/admin/products/${id}/moderation`, { action, reason })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin-products'] }),
  })
  if (products.isLoading) return <Loading />
  if (products.isError || !products.data) return <AdminLoadError retry={() => products.refetch()} />
  return <div className="admin-table-wrap"><div className="admin-toolbar"><form onSubmit={(event) => { event.preventDefault(); const value = String(new FormData(event.currentTarget).get('query') || '').trim(); setPage(0); setQuery(value) }}><Search /><input name="query" defaultValue={query} placeholder="상품명 검색" /><button className="button small secondary">검색</button></form><span>총 {products.data.totalElements}개</span></div>
    <table><thead><tr><th>상품</th><th>판매자</th><th>가격</th><th>상태</th><th>관리</th></tr></thead><tbody>{products.data.content.map((product) => (
      <tr key={product.id}><td><strong>{product.title}</strong><small>#{product.id} · {dateTime(product.createdAt)}</small></td><td>{product.sellerNickname}</td><td>{won(product.price)}</td><td><StatusBadge status={product.saleStatus} /></td>
        <td><select defaultValue="" aria-label="상품 관리" onChange={(e) => { if (e.target.value) moderate.mutate({ id: product.id, action: e.target.value }); e.target.value = '' }}><option value="">작업 선택</option><option value="HIDE">숨김</option><option value="UNHIDE">숨김 해제</option><option value="DELETE">삭제</option></select></td></tr>
    ))}</tbody></table><PageControls page={products.data.number} totalPages={products.data.totalPages} onPage={setPage} />
  </div>
}

interface Report {
  id: number
  reporterId: number
  targetType: string
  targetId: number
  reportType: string
  reason: string
  status: string
  riskScore: number
  createdAt: string
  attachments?: Array<{ id: number; url: string; contentType: string }>
}

function Reports() {
  const queryClient = useQueryClient()
  const [page, setPage] = useState(0)
  const reports = useQuery({
    queryKey: ['admin-reports'],
    queryFn: () => api.get<Report[]>('/admin/reports').then((r) => r.data),
  })
  const resolve = useMutation({
    mutationFn: async ({ report, approved }: { report: Report; approved: boolean }) => {
      const resolution = window.prompt('처리 결과와 근거를 입력해 주세요.')
      if (!resolution || resolution.length < 5) throw new Error('처리 사유가 필요합니다.')
      const action = approved ? window.prompt('조치: NONE, HIDE, DELETE, SUSPEND, BAN 중 선택', 'HIDE') || 'NONE' : 'NONE'
      await ensureCsrf()
      return api.post(`/admin/reports/${report.id}/resolve`, { approved, resolution, action })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin-reports'] }),
  })
  if (reports.isLoading) return <Loading />
  if (reports.isError) return <AdminLoadError retry={() => reports.refetch()} />
  const items = reports.data ?? []
  const pageSize = 10
  const pageItems = items.slice(page * pageSize, (page + 1) * pageSize)
  return <><div className="moderation-queue">{pageItems.map((report) => (
    <article key={report.id}>
      <div><span className={`risk risk-${report.riskScore >= 70 ? 'high' : report.riskScore >= 40 ? 'medium' : 'low'}`}>위험 {report.riskScore}</span><small>{dateTime(report.createdAt)}</small></div>
      <h3>{report.targetType} #{report.targetId}</h3><strong>{report.reportType}</strong><p>{report.reason}</p>
      {report.attachments?.length ? <div className="report-evidence">{report.attachments.map((attachment) => <a key={attachment.id} href={attachment.url} target="_blank" rel="noreferrer"><img src={attachment.url} alt="신고 증거 이미지" /></a>)}</div> : null}
      <footer><button className="button secondary small" onClick={() => resolve.mutate({ report, approved: false })}>기각</button><button className="button primary small" onClick={() => resolve.mutate({ report, approved: true })}>승인 및 조치</button></footer>
    </article>
  ))}</div><PageControls page={page} totalPages={Math.ceil(items.length / pageSize)} onPage={setPage} /></>
}

interface AdminTransaction {
  id: number; productTitle: string; buyerNickname: string; sellerNickname: string
  status: string; agreedPrice: number; tradeMethod: string; createdAt: string
}

function Transactions() {
  const [page, setPage] = useState(0)
  const transactions = useQuery({
    queryKey: ['admin-transactions', page],
    queryFn: () => api.get<Page<AdminTransaction>>('/admin/transactions', { params: { page, size: 20 } }).then((response) => response.data),
  })
  if (transactions.isLoading) return <Loading />
  if (transactions.isError || !transactions.data) return <AdminLoadError retry={() => transactions.refetch()} />
  return <div className="admin-table-wrap"><table><thead><tr><th>거래</th><th>당사자</th><th>금액</th><th>상태</th></tr></thead><tbody>{transactions.data.content.map((trade) => <tr key={trade.id}>
    <td><strong>{trade.productTitle}</strong><small>#{trade.id} · {dateTime(trade.createdAt)}</small></td>
    <td>{trade.buyerNickname} ↔ {trade.sellerNickname}</td><td>{won(trade.agreedPrice)}</td><td><StatusBadge status={trade.status} /></td>
  </tr>)}</tbody></table><PageControls page={transactions.data.number} totalPages={transactions.data.totalPages} onPage={setPage} /></div>
}

interface AdminPayment { id: number; transactionId: number; provider: string; amount: number; status: string; createdAt: string }
interface AdminRefund { id: number; paymentId: number; amount: number; status: string; reason: string; createdAt: string }

function Payments() {
  const payments = useQuery({ queryKey: ['admin-payments'], queryFn: () => api.get<Page<AdminPayment>>('/admin/payments').then((r) => r.data) })
  const refunds = useQuery({ queryKey: ['admin-refunds'], queryFn: () => api.get<Page<AdminRefund>>('/admin/refunds').then((r) => r.data) })
  if (!payments.data || !refunds.data) return <Loading />
  return <div className="admin-panels"><section className="admin-table-wrap"><h2>결제</h2><table><thead><tr><th>ID</th><th>거래</th><th>금액</th><th>상태</th></tr></thead><tbody>{payments.data.content.map((payment) => <tr key={payment.id}><td>#{payment.id}<small>{dateTime(payment.createdAt)}</small></td><td>#{payment.transactionId}</td><td>{won(payment.amount)}</td><td><StatusBadge status={payment.status} /></td></tr>)}</tbody></table></section>
    <section className="admin-table-wrap"><h2>환불</h2><table><thead><tr><th>ID</th><th>결제</th><th>금액</th><th>사유·상태</th></tr></thead><tbody>{refunds.data.content.map((refund) => <tr key={refund.id}><td>#{refund.id}<small>{dateTime(refund.createdAt)}</small></td><td>#{refund.paymentId}</td><td>{won(refund.amount)}</td><td><StatusBadge status={refund.status} /><small>{refund.reason}</small></td></tr>)}</tbody></table></section></div>
}

interface AdminDispute { id: number; transactionId: number; openedBy: number; reason: string; status: string; createdAt: string }

function Disputes() {
  const queryClient = useQueryClient()
  const [page, setPage] = useState(0)
  const disputes = useQuery({ queryKey: ['admin-disputes'], queryFn: () => api.get<AdminDispute[]>('/admin/disputes').then((r) => r.data) })
  const resolve = useMutation({
    mutationFn: async ({ id, action }: { id: number; action: 'RESUME' | 'COMPLETE' | 'CANCEL' | 'REFUND' }) => {
      const resolution = window.prompt('분쟁 처리 결과와 근거를 입력해 주세요.')
      if (!resolution || resolution.length < 5) throw new Error('처리 사유가 필요합니다.')
      await ensureCsrf()
      return api.post(`/admin/disputes/${id}/resolve`, { resolution, action })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin-disputes'] }),
  })
  if (disputes.isLoading) return <Loading />
  if (disputes.isError || !disputes.data) return <AdminLoadError retry={() => disputes.refetch()} />
  const pageSize = 10
  const pageItems = disputes.data.slice(page * pageSize, (page + 1) * pageSize)
  return <><div className="moderation-queue">{pageItems.map((dispute) => <article key={dispute.id}><div><StatusBadge status={dispute.status} /><small>{dateTime(dispute.createdAt)}</small></div><h3>거래 #{dispute.transactionId}</h3><p>{dispute.reason}</p><footer><button className="button secondary small" onClick={() => resolve.mutate({ id: dispute.id, action: 'RESUME' })}>거래 재개</button><button className="button secondary small" onClick={() => resolve.mutate({ id: dispute.id, action: 'COMPLETE' })}>거래 완료</button><button className="button ghost small" onClick={() => resolve.mutate({ id: dispute.id, action: 'CANCEL' })}>거래 취소</button><button className="button primary small" onClick={() => resolve.mutate({ id: dispute.id, action: 'REFUND' })}>환불 후 종료</button></footer></article>)}</div><PageControls page={page} totalPages={Math.ceil(disputes.data.length / pageSize)} onPage={setPage} /></>
}

interface AdminReview { id: number; transactionId: number; reviewerNickname: string; revieweeNickname: string; rating: number; content: string; visible: boolean; createdAt: string }

function Reviews() {
  const queryClient = useQueryClient()
  const reviews = useQuery({ queryKey: ['admin-reviews'], queryFn: () => api.get<Page<AdminReview>>('/admin/reviews').then((r) => r.data) })
  const moderate = useMutation({
    mutationFn: async ({ id, action }: { id: number; action: string }) => {
      const reason = window.prompt('후기 관리 사유를 입력해 주세요.')
      if (!reason || reason.length < 5) throw new Error('관리 사유가 필요합니다.')
      await ensureCsrf(); return api.post(`/admin/reviews/${id}/moderation`, { action, reason })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin-reviews'] }),
  })
  if (!reviews.data) return <Loading />
  return <div className="moderation-queue">{reviews.data.content.map((review) => <article key={review.id}><div><span>{'★'.repeat(review.rating)}</span><small>{dateTime(review.createdAt)}</small></div><h3>{review.reviewerNickname} → {review.revieweeNickname}</h3><p>{review.content}</p><footer><StatusBadge status={review.visible ? 'ACTIVE' : 'HIDDEN'} /><button className="button secondary small" onClick={() => moderate.mutate({ id: review.id, action: review.visible ? 'HIDE' : 'UNHIDE' })}>{review.visible ? '숨김' : '복원'}</button><button className="button ghost danger small" onClick={() => moderate.mutate({ id: review.id, action: 'DELETE' })}>삭제</button></footer></article>)}</div>
}

interface AdminChannel { id: number; type: string; name: string; locked: boolean }
interface AdminPublicMessage { id: number; channelName: string; senderNickname: string; content: string; createdAt: string }

function PublicChatAdmin() {
  const queryClient = useQueryClient()
  const channels = useQuery({ queryKey: ['admin-public-channels'], queryFn: () => api.get<AdminChannel[]>('/admin/public-chat/channels').then((r) => r.data) })
  const messages = useQuery({ queryKey: ['admin-public-messages'], queryFn: () => api.get<Page<AdminPublicMessage>>('/admin/public-chat/messages').then((r) => r.data) })
  const moderate = useMutation({
    mutationFn: async ({ path, action }: { path: string; action: string }) => {
      const reason = window.prompt('공개 채팅 관리 사유를 입력해 주세요.')
      if (!reason || reason.length < 5) throw new Error('관리 사유가 필요합니다.')
      await ensureCsrf(); return api.post(path, { action, reason })
    },
    onSuccess: () => { void queryClient.invalidateQueries({ queryKey: ['admin-public-channels'] }); void queryClient.invalidateQueries({ queryKey: ['admin-public-messages'] }) },
  })
  if (!channels.data || !messages.data) return <Loading />
  return <div className="admin-panels"><section><h2>채널 잠금</h2><div className="keyword-list">{channels.data.map((channel) => <div key={channel.id}><strong>{channel.name}</strong><StatusBadge status={channel.locked ? 'HIDDEN' : 'ACTIVE'} /><button className="button secondary small" onClick={() => moderate.mutate({ path: `/admin/public-chat/channels/${channel.id}/moderation`, action: channel.locked ? 'UNLOCK' : 'LOCK' })}>{channel.locked ? '잠금 해제' : '잠금'}</button></div>)}</div></section>
    <section><h2>최근 메시지</h2><div className="moderation-queue">{messages.data.content.map((message) => <article key={message.id}><div><strong>{message.channelName}</strong><small>{dateTime(message.createdAt)}</small></div><h3>{message.senderNickname}</h3><p>{message.content}</p><footer><button className="button ghost danger small" onClick={() => moderate.mutate({ path: `/admin/public-chat/messages/${message.id}/moderation`, action: 'DELETE' })}>메시지 삭제</button></footer></article>)}</div></section></div>
}

interface Keyword { id: number; keyword: string; severity: number; enabled: boolean }

function Keywords() {
  const queryClient = useQueryClient()
  const keywords = useQuery({
    queryKey: ['admin-keywords'],
    queryFn: () => api.get<Keyword[]>('/admin/keywords').then((r) => r.data),
  })
  const create = useMutation({
    mutationFn: async (form: FormData) => {
      await ensureCsrf()
      return api.post('/admin/keywords', { keyword: form.get('keyword'), severity: Number(form.get('severity')), enabled: true })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin-keywords'] }),
  })
  return <div className="keyword-panel"><form onSubmit={(e: FormEvent<HTMLFormElement>) => { e.preventDefault(); create.mutate(new FormData(e.currentTarget)); e.currentTarget.reset() }}>
    <h2>판매 제한 키워드 추가</h2><input name="keyword" required maxLength={100} placeholder="키워드" /><input name="severity" type="number" min={0} max={100} defaultValue={50} required /><button className="button primary">추가</button>
  </form><div className="keyword-list">{keywords.data?.map((keyword) => <div key={keyword.id}><span>{keyword.keyword}</span><i style={{ width: `${keyword.severity}%` }} /><strong>{keyword.severity}</strong><StatusBadge status={keyword.enabled ? 'ACTIVE' : 'DISABLED'} /></div>)}</div></div>
}

function Announcements() {
  const queryClient = useQueryClient()
  const announcements = useQuery({
    queryKey: ['admin-announcements'],
    queryFn: () => api.get<Array<{ id: number; title: string; content: string; pinned: boolean; createdAt: string }>>('/admin/announcements').then((r) => r.data),
  })
  const create = useMutation({
    mutationFn: async (form: FormData) => {
      await ensureCsrf()
      return api.post('/admin/announcements', { title: form.get('title'), content: form.get('content'), pinned: form.has('pinned') })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin-announcements'] }),
  })
  const update = useMutation({
    mutationFn: async (item: { id: number; title: string; content: string; pinned: boolean }) => {
      const title = window.prompt('공지 제목', item.title)
      if (!title) throw new Error('제목이 필요합니다.')
      const content = window.prompt('공지 내용', item.content)
      if (!content) throw new Error('내용이 필요합니다.')
      await ensureCsrf()
      return api.put(`/admin/announcements/${item.id}`, { title, content, pinned: item.pinned })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin-announcements'] }),
  })
  const remove = useMutation({
    mutationFn: async (id: number) => { await ensureCsrf(); return api.delete(`/admin/announcements/${id}`) },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin-announcements'] }),
  })
  return <div className="announcement-admin"><form onSubmit={(e: FormEvent<HTMLFormElement>) => { e.preventDefault(); create.mutate(new FormData(e.currentTarget)); e.currentTarget.reset() }}>
    <h2>새 공지 등록</h2><label>제목<input name="title" required maxLength={200} /></label><label>내용<textarea name="content" required maxLength={20000} /></label><label className="check-label"><input type="checkbox" name="pinned" /> 상단 고정</label><button className="button primary">공지 등록</button>
  </form><div>{announcements.data?.map((item) => <article key={item.id}><p><strong>{item.title}</strong>{item.pinned && <span>고정</span>}</p><small>{dateTime(item.createdAt)}</small><div>{item.content}</div><footer><button className="button secondary small" onClick={() => update.mutate(item)}>수정</button><button className="button ghost danger small" onClick={() => { if (window.confirm('공지를 삭제할까요?')) remove.mutate(item.id) }}>삭제</button></footer></article>)}</div></div>
}

interface Audit {
  id: number
  actorId?: number
  action: string
  targetType?: string
  targetId?: number
  reason?: string
  beforeState?: string
  afterState?: string
  createdAt: string
}

function AuditLogs() {
  const logs = useQuery({
    queryKey: ['admin-audit'],
    queryFn: () => api.get<Page<Audit>>('/admin/audit-logs').then((r) => r.data),
  })
  if (!logs.data) return <Loading />
  return <div className="admin-table-wrap"><table><thead><tr><th>시간</th><th>작업자</th><th>작업</th><th>대상</th><th>변경</th><th>사유</th></tr></thead><tbody>{logs.data.content.map((log) => (
    <tr key={log.id}><td>{dateTime(log.createdAt)}</td><td>#{log.actorId ?? '-'}</td><td><code>{log.action}</code></td><td>{log.targetType} #{log.targetId}</td><td><small>{log.beforeState || '-'} → {log.afterState || '-'}</small></td><td>{log.reason || '-'}</td></tr>
  ))}</tbody></table></div>
}

function PageControls({ page, totalPages, onPage }: { page: number; totalPages: number; onPage: (page: number) => void }) {
  if (totalPages <= 1) return null
  return <nav className="pagination" aria-label="페이지 이동"><button className="button small secondary" disabled={page <= 0} onClick={() => onPage(page - 1)}>이전</button><span>{page + 1} / {totalPages}</span><button className="button small secondary" disabled={page + 1 >= totalPages} onClick={() => onPage(page + 1)}>다음</button></nav>
}

function AdminLoadError({ retry }: { retry: () => unknown }) {
  return <div className="form-alert">관리 데이터를 불러오지 못했습니다. <button className="text-button" onClick={() => retry()}>다시 시도</button></div>
}
