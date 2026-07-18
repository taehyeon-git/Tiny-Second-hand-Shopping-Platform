import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { beforeEach, vi } from 'vitest'
import { AuthPage } from './AuthPage'
import { api, ensureCsrf } from '../lib/api'

vi.mock('../lib/api', () => ({
  api: {
    get: vi.fn(),
    post: vi.fn(),
  },
  ensureCsrf: vi.fn(),
  errorMessage: (error: unknown) => error instanceof Error ? error.message : '요청을 처리하지 못했습니다.',
}))

describe('비밀번호 재설정 요청', () => {
  beforeEach(() => {
    vi.mocked(ensureCsrf).mockImplementation(() => new Promise((resolve) => setTimeout(resolve, 0)))
    vi.mocked(api.post).mockResolvedValue({ data: {} })
    vi.mocked(api.get).mockRejectedValue(new Error('개발용 메일 없음'))
  })

  it('비동기 CSRF 조회 후에도 제출한 이메일을 사용한다', async () => {
    const user = userEvent.setup()
    render(
      <MemoryRouter>
        <AuthPage mode="forgot" />
      </MemoryRouter>,
    )

    await user.type(screen.getByLabelText('이메일'), 'buyer@example.com')
    await user.click(screen.getByRole('button', { name: '재설정 안내 받기' }))

    expect(await screen.findByText('안내를 확인해 주세요')).toBeInTheDocument()
    expect(api.post).toHaveBeenCalledWith('/auth/password/reset/request', {
      email: 'buyer@example.com',
    })
  })
})
