import { Navigate, useLocation } from 'react-router-dom'
import { useAuth } from '../store/auth'
import { Loading } from './Loading'

export function RequireAuth({ children }: { children: React.ReactNode }) {
  const { user, ready } = useAuth()
  const location = useLocation()

  if (!ready) return <Loading label="로그인 상태 확인 중" />
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />
  return children
}

export function RequireAdmin({ children }: { children: React.ReactNode }) {
  const { user, ready } = useAuth()
  if (!ready) return <Loading label="권한 확인 중" />
  if (!user) return <Navigate to="/login" replace />
  if (user.role !== 'ADMIN') return <Navigate to="/403" replace />
  return children
}
