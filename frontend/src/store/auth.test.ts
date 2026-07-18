import { beforeEach, vi } from 'vitest'
import { api, ensureCsrf } from '../lib/api'
import { queryClient } from '../lib/queryClient'
import { getExpectedUserId, rememberExpectedUserId } from '../lib/sessionIdentity'
import type { UserSession } from '../types'
import { useAuth } from './auth'

vi.mock('../lib/api', () => ({
  api: {
    get: vi.fn(),
    post: vi.fn(),
  },
  ensureCsrf: vi.fn(),
}))

const seller: UserSession = {
  id: 2,
  email: 'seller@example.com',
  loginId: 'seller',
  nickname: '연남동 정리왕',
  role: 'USER',
  status: 'ACTIVE',
}

const buyer: UserSession = {
  id: 4,
  email: 'buyer2@example.com',
  loginId: 'buyer2',
  nickname: '김옥규',
  role: 'USER',
  status: 'ACTIVE',
}

describe('인증 세션 동기화', () => {
  beforeEach(() => {
    window.sessionStorage.clear()
    queryClient.clear()
    vi.clearAllMocks()
    vi.mocked(ensureCsrf).mockResolvedValue(undefined)
    useAuth.setState({ user: null, ready: false, sessionNotice: null })
  })

  it('새로고침 응답이 다른 사용자이면 화면 계정을 조용히 바꾸지 않는다', async () => {
    rememberExpectedUserId(seller.id)
    vi.mocked(api.get).mockResolvedValue({ data: buyer })

    await useAuth.getState().bootstrap()

    expect(useAuth.getState().user).toBeNull()
    expect(useAuth.getState().ready).toBe(true)
    expect(useAuth.getState().sessionNotice).toContain('로그인 계정이 변경')
    expect(getExpectedUserId()).toBe(seller.id)
  })

  it('명시적으로 로그인하면 탭의 예상 사용자와 화면 상태를 함께 갱신한다', async () => {
    rememberExpectedUserId(buyer.id)
    vi.mocked(api.post).mockResolvedValue({ data: seller })

    await useAuth.getState().login('seller', 'Seller1234!')

    expect(useAuth.getState().user?.id).toBe(seller.id)
    expect(useAuth.getState().sessionNotice).toBeNull()
    expect(getExpectedUserId()).toBe(seller.id)
  })
})
