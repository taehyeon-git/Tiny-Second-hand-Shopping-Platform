import { type ReactNode, useEffect } from 'react'
import { useAuth } from './store/auth'

export function Bootstrap({ children }: { children: ReactNode }) {
  const bootstrap = useAuth((state) => state.bootstrap)

  useEffect(() => {
    void bootstrap()
  }, [bootstrap])

  return children
}
