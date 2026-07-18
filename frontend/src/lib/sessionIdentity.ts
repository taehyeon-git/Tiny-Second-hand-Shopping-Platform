const EXPECTED_USER_KEY = 'tiny-market:expected-user-id'
const SESSION_EVENT = 'tiny-market:session-conflict'
const SESSION_CHANNEL = 'tiny-market:auth-session'

export const SESSION_CONFLICT_MESSAGE =
  '다른 탭에서 로그인 계정이 변경되었습니다. 잘못된 계정으로 처리되지 않도록 현재 작업을 중단했습니다.'

export class SessionIdentityError extends Error {
  constructor(message = SESSION_CONFLICT_MESSAGE) {
    super(message)
    this.name = 'SessionIdentityError'
  }
}

export function getExpectedUserId() {
  if (typeof window === 'undefined') return null
  const value = window.sessionStorage.getItem(EXPECTED_USER_KEY)
  if (!value) return null
  const parsed = Number(value)
  return Number.isSafeInteger(parsed) && parsed > 0 ? parsed : null
}

export function rememberExpectedUserId(userId: number) {
  if (typeof window !== 'undefined') {
    window.sessionStorage.setItem(EXPECTED_USER_KEY, String(userId))
  }
}

export function forgetExpectedUserId() {
  if (typeof window !== 'undefined') {
    window.sessionStorage.removeItem(EXPECTED_USER_KEY)
  }
}

export function reportSessionConflict(message = SESSION_CONFLICT_MESSAGE) {
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new CustomEvent<string>(SESSION_EVENT, { detail: message }))
  }
}

export function broadcastSessionChange(userId: number | null) {
  if (typeof BroadcastChannel === 'undefined') return
  const channel = new BroadcastChannel(SESSION_CHANNEL)
  channel.postMessage({ userId })
  channel.close()
}

export function subscribeToSessionChanges(
  onConflict: (message: string) => void,
  onSharedSessionChange: (userId: number | null) => void,
) {
  if (typeof window === 'undefined') return () => undefined

  const conflictListener = (event: Event) => {
    const detail = (event as CustomEvent<string>).detail
    onConflict(detail || SESSION_CONFLICT_MESSAGE)
  }
  window.addEventListener(SESSION_EVENT, conflictListener)

  const channel = typeof BroadcastChannel === 'undefined'
    ? null
    : new BroadcastChannel(SESSION_CHANNEL)
  if (channel) {
    channel.onmessage = (event: MessageEvent<{ userId?: number | null }>) => {
      const userId = event.data?.userId
      onSharedSessionChange(typeof userId === 'number' ? userId : null)
    }
  }

  return () => {
    window.removeEventListener(SESSION_EVENT, conflictListener)
    channel?.close()
  }
}
