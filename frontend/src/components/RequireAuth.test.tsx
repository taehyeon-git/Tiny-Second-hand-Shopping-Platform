import { render, screen } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach } from 'vitest'
import { RequireAdmin, RequireAuth } from './RequireAuth'
import { useAuth } from '../store/auth'

describe('route guards', () => {
  beforeEach(() => useAuth.setState({ user: null, ready: true }))

  it('redirects anonymous users to login', () => {
    render(
      <MemoryRouter initialEntries={['/mypage']}>
        <Routes>
          <Route path="/login" element={<div>로그인 화면</div>} />
          <Route path="/mypage" element={<RequireAuth><div>마이페이지</div></RequireAuth>} />
        </Routes>
      </MemoryRouter>,
    )
    expect(screen.getByText('로그인 화면')).toBeInTheDocument()
  })

  it('blocks a normal user from admin pages', () => {
    useAuth.setState({
      ready: true,
      user: {
        id: 1,
        email: 'user@example.com',
        loginId: 'user',
        nickname: '이웃',
        role: 'USER',
        status: 'ACTIVE',
      },
    })
    render(
      <MemoryRouter initialEntries={['/admin']}>
        <Routes>
          <Route path="/403" element={<div>권한 없음</div>} />
          <Route path="/admin" element={<RequireAdmin><div>관리자</div></RequireAdmin>} />
        </Routes>
      </MemoryRouter>,
    )
    expect(screen.getByText('권한 없음')).toBeInTheDocument()
  })
})
