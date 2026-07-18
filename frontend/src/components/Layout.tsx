import {
  Bell,
  Heart,
  LogOut,
  Menu,
  MessageCircle,
  Plus,
  Search,
  ShieldCheck,
  ShoppingBag,
  UserRound,
  X,
} from 'lucide-react'
import { FormEvent, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { api } from '../lib/api'
import { useAuth } from '../store/auth'

export function Layout() {
  const { user, logout, sessionNotice, clearSessionNotice } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const chatRoute = location.pathname === '/chat' || location.pathname.startsWith('/chat/')
  const [menuOpen, setMenuOpen] = useState(false)
  const [query, setQuery] = useState('')
  const unread = useQuery({
    queryKey: ['notifications', 'unread'],
    queryFn: () => api.get<{ count: number }>('/notifications/unread-count').then((r) => r.data.count),
    enabled: Boolean(user),
    refetchInterval: 30_000,
  })

  function search(event: FormEvent) {
    event.preventDefault()
    const value = query.trim()
    navigate(value ? `/products?keyword=${encodeURIComponent(value)}` : '/products')
    setMenuOpen(false)
  }

  async function signOut() {
    try {
      await logout()
      navigate('/')
    } catch {
      navigate('/login')
    }
  }

  return (
    <div className={chatRoute ? 'app-shell chat-shell' : 'app-shell'}>
      <a className="skip-link" href="#main-content">본문으로 바로가기</a>
      <header className="site-header">
        <div className="topbar">
          <div className="header-inner">
            <Link className="brand" to="/" onClick={() => setMenuOpen(false)}>
              <span className="brand-mark">다시</span>
              <span>
                <strong>다시마켓</strong>
                <small>우리 동네 물건의 두 번째 시작</small>
              </span>
            </Link>

            <form className="global-search" role="search" onSubmit={search}>
              <Search size={19} aria-hidden="true" />
              <input
                aria-label="상품 검색"
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                placeholder="어떤 물건을 찾고 계세요?"
              />
              <button type="submit">찾기</button>
            </form>

            <nav className="header-actions" aria-label="사용자 메뉴">
              {user ? (
                <>
                  <NavLink to="/favorites" aria-label="찜 목록"><Heart size={21} /><span>찜</span></NavLink>
                  <NavLink to="/chat" aria-label="채팅"><MessageCircle size={21} /><span>채팅</span></NavLink>
                  <NavLink className="notification-link" to="/notifications" aria-label="알림">
                    <Bell size={21} /><span>알림</span>
                    {(unread.data ?? 0) > 0 && <b>{Math.min(unread.data ?? 0, 99)}</b>}
                  </NavLink>
                  <NavLink to="/mypage"><UserRound size={21} /><span>{user.nickname}</span></NavLink>
                  <Link className="sell-button" to="/products/new"><Plus size={18} /> 판매하기</Link>
                </>
              ) : (
                <>
                  <Link to="/login">로그인</Link>
                  <Link className="sell-button" to="/signup">시작하기</Link>
                </>
              )}
              <button
                className="mobile-menu-button"
                type="button"
                aria-expanded={menuOpen}
                aria-label="메뉴 열기"
                onClick={() => setMenuOpen((value) => !value)}
              >
                {menuOpen ? <X /> : <Menu />}
              </button>
            </nav>
          </div>
        </div>

        <div className={menuOpen ? 'category-bar open' : 'category-bar'}>
          <div className="category-inner">
            <nav aria-label="주요 메뉴">
              <NavLink to="/products" onClick={() => setMenuOpen(false)}><ShoppingBag size={17} /> 전체 상품</NavLink>
              <NavLink to="/recommendations" onClick={() => setMenuOpen(false)}>맞춤 추천</NavLink>
              <NavLink to="/public-chat" onClick={() => setMenuOpen(false)}>동네 이야기</NavLink>
              <NavLink to="/announcements" onClick={() => setMenuOpen(false)}>공지사항</NavLink>
              {user?.role === 'ADMIN' && (
                <NavLink className="admin-link" to="/admin" onClick={() => setMenuOpen(false)}>
                  <ShieldCheck size={17} /> 관리자
                </NavLink>
              )}
            </nav>
            {user && (
              <button className="text-button mobile-logout" onClick={signOut}>
                <LogOut size={16} /> 로그아웃
              </button>
            )}
          </div>
        </div>
      </header>

      {sessionNotice && (
        <div className="session-warning" role="alert">
          <span>{sessionNotice} 동시에 두 계정을 테스트하려면 localhost와 127.0.0.1을 각각 사용해 주세요.</span>
          <Link to="/login">로그인 확인</Link>
          <button type="button" aria-label="세션 안내 닫기" onClick={clearSessionNotice}>×</button>
        </div>
      )}

      <main id="main-content">
        <Outlet />
      </main>

      {!chatRoute && <footer className="site-footer">
        <div className="footer-inner">
          <div>
            <Link className="footer-brand" to="/">다시마켓</Link>
            <p>좋은 물건이 필요한 이웃에게 다시 닿도록.<br />안전하고 다정한 동네 거래를 만듭니다.</p>
          </div>
          <nav aria-label="하단 메뉴">
            <Link to="/terms">이용약관</Link>
            <Link to="/privacy">개인정보 처리방침</Link>
            <Link to="/announcements">공지사항</Link>
            <Link to="/reports">신고 내역</Link>
          </nav>
          <p className="footer-note">
            다시마켓은 결제수단의 카드번호나 CVC를 저장하지 않습니다.<br />
            © 2026 Dasi Market. Local development edition.
          </p>
        </div>
      </footer>}
    </div>
  )
}
