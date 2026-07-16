import { create } from 'zustand'
import { api, ensureCsrf } from '../lib/api'
import type { UserSession } from '../types'

interface AuthState {
  user: UserSession | null
  ready: boolean
  setUser: (user: UserSession | null) => void
  bootstrap: () => Promise<void>
  login: (loginIdOrEmail: string, password: string) => Promise<UserSession>
  logout: () => Promise<void>
}

export const useAuth = create<AuthState>((set) => ({
  user: null,
  ready: false,
  setUser: (user) => set({ user }),
  bootstrap: async () => {
    try {
      await ensureCsrf()
      const { data } = await api.get<UserSession>('/auth/me')
      set({ user: data, ready: true })
    } catch {
      set({ user: null, ready: true })
    }
  },
  login: async (loginIdOrEmail, password) => {
    await ensureCsrf()
    const { data } = await api.post<UserSession>('/auth/login', { loginIdOrEmail, password })
    set({ user: data })
    return data
  },
  logout: async () => {
    await ensureCsrf()
    await api.post('/auth/logout')
    set({ user: null })
  },
}))
