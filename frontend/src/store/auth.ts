import { create } from 'zustand'
import { api, ensureCsrf } from '../lib/api'
import { queryClient } from '../lib/queryClient'
import {
  broadcastSessionChange,
  forgetExpectedUserId,
  getExpectedUserId,
  rememberExpectedUserId,
  SESSION_CONFLICT_MESSAGE,
} from '../lib/sessionIdentity'
import type { UserSession } from '../types'

interface AuthState {
  user: UserSession | null
  ready: boolean
  sessionNotice: string | null
  setUser: (user: UserSession | null) => void
  bootstrap: () => Promise<void>
  login: (loginIdOrEmail: string, password: string) => Promise<UserSession>
  logout: () => Promise<void>
  handleSessionConflict: (message?: string) => void
  clearSessionNotice: () => void
}

let authOperation = 0

export const useAuth = create<AuthState>((set, get) => ({
  user: null,
  ready: false,
  sessionNotice: null,
  setUser: (user) => set({ user }),
  bootstrap: async () => {
    const operation = ++authOperation
    try {
      await ensureCsrf()
      const { data } = await api.get<UserSession>('/auth/me')
      if (operation !== authOperation) return

      const expectedUserId = getExpectedUserId()
      if (expectedUserId !== null && expectedUserId !== data.id) {
        queryClient.clear()
        set({ user: null, ready: true, sessionNotice: SESSION_CONFLICT_MESSAGE })
        return
      }
      if (get().user && get().user?.id !== data.id) queryClient.clear()
      rememberExpectedUserId(data.id)
      set({ user: data, ready: true, sessionNotice: null })
    } catch {
      if (operation !== authOperation) return
      const hadExpectedUser = getExpectedUserId() !== null
      forgetExpectedUserId()
      queryClient.clear()
      set({
        user: null,
        ready: true,
        sessionNotice: hadExpectedUser ? '로그인 세션이 종료되었습니다. 다시 로그인해 주세요.' : null,
      })
    }
  },
  login: async (loginIdOrEmail, password) => {
    const operation = ++authOperation
    await ensureCsrf()
    const { data } = await api.post<UserSession>('/auth/login', { loginIdOrEmail, password })
    if (operation !== authOperation) return data
    queryClient.clear()
    rememberExpectedUserId(data.id)
    set({ user: data, ready: true, sessionNotice: null })
    broadcastSessionChange(data.id)
    return data
  },
  logout: async () => {
    const operation = ++authOperation
    await ensureCsrf()
    await api.post('/auth/logout')
    if (operation !== authOperation) return
    forgetExpectedUserId()
    queryClient.clear()
    set({ user: null, ready: true, sessionNotice: null })
    broadcastSessionChange(null)
  },
  handleSessionConflict: (message = SESSION_CONFLICT_MESSAGE) => {
    authOperation++
    queryClient.clear()
    set({ user: null, ready: true, sessionNotice: message })
  },
  clearSessionNotice: () => set({ sessionNotice: null }),
}))
