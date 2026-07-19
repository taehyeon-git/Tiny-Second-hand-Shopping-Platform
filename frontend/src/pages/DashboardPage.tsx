import {
  Bell,
  BellRing,
  Ban,
  ChevronRight,
  CircleDollarSign,
  Heart,
  LayoutDashboard,
  ListChecks,
  Package,
  PackageOpen,
  Settings,
  ShieldAlert,
  ShoppingBag,
  Sparkles,
  Trash2,
  UserRound,
} from 'lucide-react'
import { FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, NavLink, useNavigate } from 'react-router-dom'
import { EmptyState } from '../components/EmptyState'
import { Loading } from '../components/Loading'
import { ProductCard } from '../components/ProductCard'
import { StatusBadge } from '../components/StatusBadge'
import { api, ensureCsrf, errorMessage } from '../lib/api'
import { dateTime, won } from '../lib/format'
import { filterTradesByRole, type TransactionRole } from '../lib/tradeFilters'
import { useAuth } from '../store/auth'
import type { Page, ProductSummary, Trade } from '../types'

type Section =
  | 'overview'
  | 'favorites'
  | 'recommendations'
  | 'recent'
  | 'transactions'
  | 'notifications'
  | 'reports'
  | 'blocks'
  | 'settings'

const sectionTitles: Record<Section, [string, string]> = {
  overview: ['마이페이지', '내 거래와 활동을 한눈에 확인하세요.'],
  favorites: ['찜한 물건', '관심 있는 물건의 가격과 판매 상태를 확인하세요.'],
  recommendations: ['맞춤 추천', '최근 관심 카테고리와 동네 인기 물건을 함께 골랐어요.'],
  recent: ['최근 본 물건', '최근 살펴본 물건을 다시 찾아보세요.'],
  transactions: ['거래 내역', '구매 요청부터 결제와 거래 완료까지 진행 상태를 확인하세요.'],
  notifications: ['알림', '거래와 채팅의 중요한 변화를 놓치지 마세요.'],
  reports: ['내 신고 내역', '접수한 신고의 검토 상태를 확인하세요.'],
  blocks: ['차단 사용자', '대화와 거래를 원하지 않는 사용자를 관리하세요.'],
  settings: ['알림 설정', '받고 싶은 알림만 선택하세요.'],
}

export function DashboardPage({ section, transactionRole = 'all' }: { section: Section; transactionRole?: TransactionRole }) {
  const user = useAuth((state) => state.user)!
  const [defaultTitle, defaultDescription] = sectionTitles[section]
  const [title, description] = section === 'transactions' && transactionRole !== 'all'
    ? transactionRole === 'buyer'
      ? ['구매 내역', '구매자로 참여한 거래만 확인하세요.']
      : ['판매 내역', '판매자로 참여한 거래만 확인하세요.']
    : [defaultTitle, defaultDescription]
  return (
    <div className="page-container dashboard-page">
      <aside className="dashboard-sidebar">
        <div className="dashboard-user">
          <span>{user.nickname[0]}</span>
          <div><strong>{user.nickname}</strong><small>{user.email}</small></div>
        </div>
        <nav>
          <NavLink to="/mypage"><LayoutDashboard /> 대시보드</NavLink>
          <NavLink to="/favorites"><Heart /> 찜한 물건</NavLink>
          <NavLink to="/recommendations"><Sparkles /> 맞춤 추천</NavLink>
          <NavLink to="/purchases"><ShoppingBag /> 구매 내역</NavLink>
          <NavLink to="/sales"><Package /> 판매 내역</NavLink>
          <NavLink to="/notifications"><Bell /> 알림</NavLink>
          <NavLink to="/reports"><ShieldAlert /> 신고 내역</NavLink>
          <NavLink to="/blocks"><Ban /> 차단 사용자</NavLink>
          <NavLink to="/settings/notifications"><Settings /> 알림 설정</NavLink>
        </nav>
        {user.role === 'ADMIN' && <Link className="admin-shortcut" to="/admin">관리자 화면 <ChevronRight /></Link>}
      </aside>
      <section className="dashboard-content">
        <header className="dashboard-heading"><p className="eyebrow">MY DASI</p><h1>{title}</h1><p>{description}</p></header>
        {section === 'overview' && <Overview />}
        {(section === 'favorites' || section === 'recommendations' || section === 'recent') && <ProductCollection section={section} />}
        {section === 'transactions' && <Transactions role={transactionRole} />}
        {section === 'notifications' && <Notifications />}
        {section === 'reports' && <Reports />}
        {section === 'blocks' && <Blocks />}
        {section === 'settings' && <NotificationSettings />}
      </section>
    </div>
  )
}

function Overview() {
  const user = useAuth((state) => state.user)!
  const products = useQuery({
    queryKey: ['products', 'mine'],
    queryFn: () => api.get<ProductSummary[]>('/products/mine').then((r) => r.data),
  })
  const trades = useQuery({
    queryKey: ['transactions'],
    queryFn: () => api.get<Trade[]>('/transactions').then((r) => r.data),
  })
  const unread = useQuery({
    queryKey: ['notifications', 'unread'],
    queryFn: () => api.get<{ count: number }>('/notifications/unread-count').then((r) => r.data.count),
  })
  return (
    <>
      <div className="dashboard-welcome">
        <div><span className="avatar large">{user.nickname[0]}</span><div><h2>{user.nickname}님, 반가워요.</h2><p>{user.region || '활동 지역을 설정하면 더 가까운 물건을 추천할 수 있어요.'}</p></div></div>
        <Link className="button secondary" to={`/users/${user.id}`}><UserRound /> 공개 프로필 보기</Link>
      </div>
      <ProfileSettings />
      <div className="stat-cards">
        <Link to="/sales"><span><Package /></span><p>등록한 상품<strong>{products.data?.length ?? 0}</strong></p><ChevronRight /></Link>
        <Link to="/transactions"><span><ListChecks /></span><p>진행 중 거래<strong>{trades.data?.filter((trade) => !['COMPLETED', 'CANCELLED', 'REJECTED', 'REFUNDED'].includes(trade.status)).length ?? 0}</strong></p><ChevronRight /></Link>
        <Link to="/notifications"><span><BellRing /></span><p>읽지 않은 알림<strong>{unread.data ?? 0}</strong></p><ChevronRight /></Link>
      </div>
      <section className="dashboard-section">
        <div className="section-heading"><div><h2>최근 거래</h2><p>마지막으로 변동된 거래 상태입니다.</p></div><Link to="/transactions">전체 보기</Link></div>
        <TradeList trades={(trades.data ?? []).slice(0, 4)} />
      </section>
      <section className="dashboard-section">
        <div className="section-heading"><div><h2>내가 등록한 상품</h2></div><Link className="button small primary" to="/products/new">새 상품 등록</Link></div>
        {products.data?.length ? (
          <div className="mini-product-list">{products.data.slice(0, 4).map((product) => (
            <Link key={product.id} to={`/products/${product.id}`}>
              {product.thumbnailUrl ? <img src={product.thumbnailUrl} alt="" /> : <span className="mini-placeholder">다시</span>}
              <p><strong>{product.title}</strong><small>{won(product.price)}</small></p><StatusBadge status={product.saleStatus} /><ChevronRight />
            </Link>
          ))}</div>
        ) : <EmptyState icon={PackageOpen} title="등록한 상품이 없어요" description="집에서 쉬고 있는 물건에 두 번째 시작을 선물해 보세요." />}
      </section>
    </>
  )
}

interface MyProfile {
  id: number
  nickname: string
  bio?: string
  region?: string
  profileImageUrl?: string
}

function ProfileSettings() {
  const queryClient = useQueryClient()
  const bootstrap = useAuth((state) => state.bootstrap)
  const profile = useQuery({
    queryKey: ['my-profile'],
    queryFn: () => api.get<MyProfile>('/users/me/profile').then((response) => response.data),
  })
  const update = useMutation({
    mutationFn: async (form: FormData) => {
      await ensureCsrf()
      await api.patch('/users/me/profile', {
        nickname: form.get('nickname'),
        bio: form.get('bio'),
        region: form.get('region'),
      })
      const image = form.get('image')
      if (image instanceof File && image.size > 0) {
        const body = new FormData()
        body.append('file', image)
        await api.post('/users/me/profile/image', body)
      }
    },
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['my-profile'] })
      await bootstrap()
    },
  })
  const password = useMutation({
    mutationFn: async (form: FormData) => {
      await ensureCsrf()
      return api.post('/auth/password/change', {
        currentPassword: form.get('currentPassword'),
        newPassword: form.get('newPassword'),
      })
    },
  })
  if (!profile.data) return null
  return (
    <details className="profile-settings">
      <summary><UserRound /> 프로필·계정 설정</summary>
      <div className="profile-settings-grid">
        <form onSubmit={(event) => { event.preventDefault(); update.mutate(new FormData(event.currentTarget)) }}>
          <h3>공개 프로필</h3>
          {profile.data.profileImageUrl && <img className="profile-preview" src={profile.data.profileImageUrl} alt="현재 프로필" />}
          <label>프로필 이미지<input name="image" type="file" accept="image/jpeg,image/png" /></label>
          <label>닉네임<input name="nickname" defaultValue={profile.data.nickname} required minLength={2} maxLength={20} /></label>
          <label>소개<textarea name="bio" defaultValue={profile.data.bio} maxLength={500} /></label>
          <label>활동 지역<input name="region" defaultValue={profile.data.region} maxLength={100} /></label>
          <button className="button primary small" disabled={update.isPending}>프로필 저장</button>
          {update.isSuccess && <small className="success-text">프로필을 저장했습니다.</small>}
          {update.isError && <small className="field-error">{errorMessage(update.error)}</small>}
        </form>
        <form onSubmit={(event) => { event.preventDefault(); password.mutate(new FormData(event.currentTarget)); event.currentTarget.reset() }}>
          <h3>비밀번호 변경</h3>
          <label>현재 비밀번호<input name="currentPassword" type="password" required /></label>
          <label>새 비밀번호<input name="newPassword" type="password" required minLength={10} maxLength={72} /></label>
          <button className="button secondary small" disabled={password.isPending}>비밀번호 변경</button>
          {password.isSuccess && <small className="success-text">비밀번호를 변경했습니다.</small>}
          {password.isError && <small className="field-error">{errorMessage(password.error)}</small>}
          <hr />
          <button className="button ghost danger small" type="button" onClick={async () => {
            if (!window.confirm('회원 탈퇴 후에는 현재 계정으로 로그인할 수 없습니다. 계속할까요?')) return
            await ensureCsrf()
            await api.delete('/users/me')
            window.location.assign('/')
          }}>회원 탈퇴</button>
        </form>
      </div>
    </details>
  )
}

function ProductCollection({ section }: { section: 'favorites' | 'recommendations' | 'recent' }) {
  const endpoint = section === 'favorites'
    ? '/favorites'
    : section === 'recent'
      ? '/recommendations/recent'
      : '/recommendations'
  const collection = useQuery({
    queryKey: [section],
    queryFn: async () => {
      const { data } = await api.get<Page<ProductSummary> | ProductSummary[]>(endpoint)
      return Array.isArray(data) ? data : data.content
    },
  })
  if (collection.isLoading) return <Loading />
  if (!collection.data?.length) {
    return <EmptyState icon={Heart} title="아직 표시할 물건이 없어요" description="마음에 드는 물건을 둘러보고 찜해 보세요." action={<Link className="button primary" to="/products">물건 둘러보기</Link>} />
  }
  return <div className="product-grid compact">{collection.data.map((product) => <ProductCard key={product.id} product={product} />)}</div>
}

function Transactions({ role }: { role: TransactionRole }) {
  const userId = useAuth((state) => state.user)!.id
  const trades = useQuery({
    queryKey: ['transactions', role],
    queryFn: () => api.get<Trade[]>('/transactions').then((r) => r.data),
    select: (items) => filterTradesByRole(items, role, userId),
  })
  if (trades.isLoading) return <Loading />
  if (trades.isError) return <div className="form-alert">거래 내역을 불러오지 못했습니다. <button className="text-button" onClick={() => trades.refetch()}>다시 시도</button></div>
  return <TradeList trades={trades.data ?? []} />
}

function TradeList({ trades }: { trades: Trade[] }) {
  if (!trades.length) return <EmptyState icon={ShoppingBag} title="아직 거래 내역이 없어요" description="마음에 드는 물건에 구매 요청을 보내보세요." />
  return (
    <div className="trade-list">{trades.map((trade) => (
      <Link key={trade.id} to={`/transactions/${trade.id}`}>
        <span className="trade-icon"><CircleDollarSign /></span>
        <div><small>거래 #{trade.id} · {dateTime(trade.createdAt)}</small><strong>{trade.productTitle}</strong><p>{trade.buyerNickname} ↔ {trade.sellerNickname}</p></div>
        <span><StatusBadge status={trade.status} /><strong>{won(trade.agreedPrice)}</strong></span>
        <ChevronRight />
      </Link>
    ))}</div>
  )
}

interface Notification {
  id: number
  type: string
  title: string
  body: string
  targetUrl?: string
  read: boolean
  createdAt: string
}

function Notifications() {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const notifications = useQuery({
    queryKey: ['notifications'],
    queryFn: () => api.get<Page<Notification>>('/notifications').then((r) => r.data),
  })
  const readAll = useMutation({
    mutationFn: async () => { await ensureCsrf(); return api.patch('/notifications/read-all') },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['notifications'] })
      void queryClient.invalidateQueries({ queryKey: ['notifications', 'unread'] })
    },
  })
  const open = useMutation({
    mutationFn: async (item: Notification) => {
      if (!item.read) {
        await ensureCsrf()
        await api.patch(`/notifications/${item.id}/read`)
      }
      return item
    },
    onSuccess: (item) => {
      void queryClient.invalidateQueries({ queryKey: ['notifications'] })
      void queryClient.invalidateQueries({ queryKey: ['notifications', 'unread'] })
      const target = item.targetUrl?.startsWith('/') && !item.targetUrl.startsWith('//')
        ? item.targetUrl
        : '/notifications'
      navigate(target)
    },
  })
  const remove = useMutation({
    mutationFn: async (id: number) => {
      await ensureCsrf()
      await api.delete(`/notifications/${id}`)
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['notifications'] })
      void queryClient.invalidateQueries({ queryKey: ['notifications', 'unread'] })
    },
  })
  if (notifications.isLoading) return <Loading />
  if (notifications.isError) return <div className="form-alert">알림을 불러오지 못했습니다. <button className="text-button" onClick={() => notifications.refetch()}>다시 시도</button></div>
  return (
    <div className="notification-wrap">
      <div className="list-toolbar"><p>최근 알림 {notifications.data?.totalElements ?? 0}개</p><button className="text-button" onClick={() => readAll.mutate()}>모두 읽음</button></div>
      {notifications.data?.content.length ? <div className="notification-list">{notifications.data.content.map((item) => (
        <article className={item.read ? 'read' : ''} key={item.id}>
          <button className="notification-open" onClick={() => open.mutate(item)} disabled={open.isPending}>
            <span><Bell /></span><div><strong>{item.title}</strong><p>{item.body}</p><small>{dateTime(item.createdAt)}</small></div>{!item.read && <i />}
          </button>
          <button className="notification-delete" aria-label="알림 삭제" onClick={() => remove.mutate(item.id)} disabled={remove.isPending}><Trash2 /></button>
        </article>
      ))}</div> : <EmptyState icon={Bell} title="새 알림이 없어요" description="거래나 채팅에 변화가 생기면 바로 알려드릴게요." />}
      {(open.isError || remove.isError || readAll.isError) && <p className="field-error">알림 처리에 실패했습니다. 다시 시도해 주세요.</p>}
    </div>
  )
}

interface Report {
  id: number
  targetType: string
  reportType: string
  reason: string
  status: string
  resolution?: string
  createdAt: string
}

function Reports() {
  const reports = useQuery({
    queryKey: ['reports'],
    queryFn: () => api.get<Report[]>('/reports').then((r) => r.data),
  })
  if (reports.isLoading) return <Loading />
  if (!reports.data?.length) return <EmptyState icon={ShieldAlert} title="접수한 신고가 없어요" description="문제가 있는 상품이나 메시지는 각 화면의 신고 버튼으로 알려주세요." />
  return (
    <div className="report-list">{reports.data.map((report) => (
      <article key={report.id}>
        <div><span className="report-number">#{report.id}</span><StatusBadge status={report.status} /><small>{dateTime(report.createdAt)}</small></div>
        <h3>{report.targetType} · {report.reportType}</h3><p>{report.reason}</p>
        {report.resolution && <div className="resolution"><strong>처리 결과</strong>{report.resolution}</div>}
      </article>
    ))}</div>
  )
}

interface BlockedUser { id: number; nickname: string; blockedAt: string }

function Blocks() {
  const queryClient = useQueryClient()
  const blocks = useQuery({
    queryKey: ['blocks'],
    queryFn: () => api.get<BlockedUser[]>('/users/me/blocks').then((r) => r.data),
  })
  const unblock = useMutation({
    mutationFn: async (id: number) => { await ensureCsrf(); return api.delete(`/users/me/blocks/${id}`) },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['blocks'] }),
  })
  if (blocks.isLoading) return <Loading />
  if (!blocks.data?.length) return <EmptyState icon={Ban} title="차단한 사용자가 없어요" description="차단하면 서로 채팅과 구매 요청을 보낼 수 없습니다." />
  return <div className="blocked-list">{blocks.data.map((item) => (
    <div key={item.id}><span className="mini-avatar">{item.nickname[0]}</span><p><strong>{item.nickname}</strong><small>{dateTime(item.blockedAt)} 차단</small></p><button className="button small secondary" onClick={() => unblock.mutate(item.id)}>차단 해제</button></div>
  ))}</div>
}

interface Preferences {
  chatEnabled: boolean
  tradeEnabled: boolean
  marketingEnabled: boolean
  favoriteChangeEnabled: boolean
}

function NotificationSettings() {
  const queryClient = useQueryClient()
  const preferences = useQuery({
    queryKey: ['notification-preferences'],
    queryFn: () => api.get<Preferences>('/notifications/preferences').then((r) => r.data),
  })
  const save = useMutation({
    mutationFn: async (value: Preferences) => { await ensureCsrf(); return api.put('/notifications/preferences', value) },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['notification-preferences'] }),
  })
  if (!preferences.data) return <Loading />
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    save.mutate({
      chatEnabled: data.has('chat'),
      tradeEnabled: data.has('trade'),
      marketingEnabled: data.has('marketing'),
      favoriteChangeEnabled: data.has('favorite'),
    })
  }
  return (
    <form className="settings-form" onSubmit={submit}>
      {[
        ['chat', '채팅 알림', '새 메시지가 도착하면 알려드려요.', preferences.data.chatEnabled],
        ['trade', '거래 알림', '구매 요청, 결제, 배송 상태를 알려드려요.', preferences.data.tradeEnabled],
        ['favorite', '찜 상품 알림', '가격이나 판매 상태가 바뀌면 알려드려요.', preferences.data.favoriteChangeEnabled],
        ['marketing', '소식과 혜택', '다시마켓의 새로운 소식을 받아보세요.', preferences.data.marketingEnabled],
      ].map(([name, title, description, checked]) => (
        <label className="toggle-row" key={String(name)}>
          <span><strong>{String(title)}</strong><small>{String(description)}</small></span>
          <input type="checkbox" name={String(name)} defaultChecked={Boolean(checked)} /><i />
        </label>
      ))}
      <button className="button primary" disabled={save.isPending}>{save.isPending ? '저장 중…' : '설정 저장'}</button>
      {save.isError && <p className="field-error">{errorMessage(save.error)}</p>}
    </form>
  )
}
