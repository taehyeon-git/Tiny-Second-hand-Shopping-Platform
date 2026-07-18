import { type ReactNode, useEffect } from 'react'
import {
  getExpectedUserId,
  SESSION_CONFLICT_MESSAGE,
  subscribeToSessionChanges,
} from './lib/sessionIdentity'
import { useAuth } from './store/auth'

export function Bootstrap({ children }: { children: ReactNode }) {
  const bootstrap = useAuth((state) => state.bootstrap)
  const handleSessionConflict = useAuth((state) => state.handleSessionConflict)

  useEffect(() => {
    void bootstrap()
  }, [bootstrap])

  useEffect(() => subscribeToSessionChanges(
    handleSessionConflict,
    (sharedUserId) => {
      const expectedUserId = getExpectedUserId()
      if (expectedUserId !== null && sharedUserId !== expectedUserId) {
        handleSessionConflict(sharedUserId === null
          ? '다른 탭에서 로그아웃되어 현재 화면의 작업을 중단했습니다.'
          : SESSION_CONFLICT_MESSAGE)
        return
      }
      void bootstrap()
    },
  ), [bootstrap, handleSessionConflict])

  return children
}
