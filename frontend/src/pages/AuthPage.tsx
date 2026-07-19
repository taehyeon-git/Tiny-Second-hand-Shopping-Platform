import { zodResolver } from '@hookform/resolvers/zod'
import { ArrowLeft, Eye, EyeOff, LockKeyhole, Mail, ShieldCheck } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { z } from 'zod'
import { api, ensureCsrf, errorMessage } from '../lib/api'
import { useAuth } from '../store/auth'

const loginSchema = z.object({
  loginIdOrEmail: z.string().min(1, '아이디 또는 이메일을 입력해 주세요.'),
  password: z.string().min(1, '비밀번호를 입력해 주세요.'),
})

const signupSchema = z.object({
  email: z.email('올바른 이메일을 입력해 주세요.'),
  loginId: z.string().regex(/^[A-Za-z0-9_]{4,30}$/, '영문, 숫자, 밑줄 4~30자로 입력해 주세요.'),
  password: z.string()
    .min(10, '10자 이상 입력해 주세요.')
    .regex(/[A-Z]/, '대문자를 포함해 주세요.')
    .regex(/[a-z]/, '소문자를 포함해 주세요.')
    .regex(/[0-9]/, '숫자를 포함해 주세요.')
    .regex(/[^A-Za-z0-9]/, '특수문자를 포함해 주세요.'),
  nickname: z.string().min(2, '2자 이상 입력해 주세요.').max(20),
  region: z.string().max(100).optional(),
})

type LoginInput = z.infer<typeof loginSchema>
type SignupInput = z.infer<typeof signupSchema>

export function AuthPage({ mode }: { mode: 'login' | 'signup' | 'forgot' | 'reset' }) {
  const user = useAuth((state) => state.user)
  if (user && (mode === 'login' || mode === 'signup')) return <Navigate to="/" replace />
  return (
    <div className="auth-page">
      <div className="auth-visual">
        <Link className="back-link" to="/"><ArrowLeft size={17} /> 홈으로</Link>
        <div>
          <span className="auth-mark">다시</span>
          <p className="eyebrow">DASI MARKET</p>
          <h1>좋은 물건과 좋은 이웃이<br />다시 만나는 곳.</h1>
          <p>상품 등록부터 안전 결제, 배송과 후기까지<br />한 번의 로그인으로 이어집니다.</p>
          <ul>
            <li><ShieldCheck /> 세션 기반 안전 로그인</li>
            <li><LockKeyhole /> 민감한 결제정보 미저장</li>
          </ul>
        </div>
      </div>
      <div className="auth-panel">
        {mode === 'login' && <LoginForm />}
        {mode === 'signup' && <SignupForm />}
        {mode === 'forgot' && <ForgotForm />}
        {mode === 'reset' && <ResetForm />}
      </div>
    </div>
  )
}

function LoginForm() {
  const login = useAuth((state) => state.login)
  const navigate = useNavigate()
  const location = useLocation()
  const [show, setShow] = useState(false)
  const [serverError, setServerError] = useState('')
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<LoginInput>({
    resolver: zodResolver(loginSchema),
  })

  async function submit(values: LoginInput) {
    setServerError('')
    try {
      await login(values.loginIdOrEmail, values.password)
      const target = (location.state as { from?: string } | null)?.from || '/'
      navigate(target, { replace: true })
    } catch (error) {
      setServerError(errorMessage(error, '로그인 정보를 확인해 주세요.'))
    }
  }

  return (
    <form className="auth-form" onSubmit={handleSubmit(submit)}>
      <div className="auth-title"><p className="eyebrow">WELCOME BACK</p><h2>다시 만나서 반가워요</h2><p>동네의 새로운 물건을 계속 둘러보세요.</p></div>
      {serverError && <div className="form-alert">{serverError}</div>}
      <label>아이디 또는 이메일
        <div className="input-with-icon"><Mail size={18} /><input autoFocus {...register('loginIdOrEmail')} placeholder="seller 또는 seller@example.com" /></div>
        {errors.loginIdOrEmail && <small className="field-error">{errors.loginIdOrEmail.message}</small>}
      </label>
      <label>비밀번호
        <div className="input-with-icon"><LockKeyhole size={18} /><input type={show ? 'text' : 'password'} {...register('password')} placeholder="비밀번호 입력" />
          <button type="button" aria-label={show ? '비밀번호 숨기기' : '비밀번호 보기'} onClick={() => setShow(!show)}>{show ? <EyeOff /> : <Eye />}</button>
        </div>
        {errors.password && <small className="field-error">{errors.password.message}</small>}
      </label>
      <div className="form-options"><label className="check-label"><input type="checkbox" /> 로그인 유지</label><Link to="/forgot-password">비밀번호 찾기</Link></div>
      <button className="button primary wide large" disabled={isSubmitting}>{isSubmitting ? '로그인 중…' : '로그인'}</button>
      <p className="auth-switch">아직 계정이 없나요? <Link to="/signup">회원가입</Link></p>
      <div className="dev-accounts">
        <strong>개발 계정</strong>
        <p>판매자 seller / Seller1234! · 구매자 buyer / Buyer1234!</p>
        <p>동시 테스트: 판매자는 localhost, 구매자는 127.0.0.1 주소를 사용하세요.</p>
      </div>
    </form>
  )
}

function SignupForm() {
  const navigate = useNavigate()
  const [serverError, setServerError] = useState('')
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<SignupInput>({
    resolver: zodResolver(signupSchema),
  })

  async function submit(values: SignupInput) {
    setServerError('')
    try {
      await ensureCsrf()
      await api.post('/auth/signup', values)
      navigate('/login', { state: { message: '회원가입이 완료되었습니다.' } })
    } catch (error) {
      setServerError(errorMessage(error))
    }
  }

  return (
    <form className="auth-form" onSubmit={handleSubmit(submit)}>
      <div className="auth-title"><p className="eyebrow">JOIN US</p><h2>다시마켓 시작하기</h2><p>필요한 정보만 받고 안전하게 보호합니다.</p></div>
      {serverError && <div className="form-alert">{serverError}</div>}
      <label>이메일<input {...register('email')} placeholder="you@example.com" />{errors.email && <small className="field-error">{errors.email.message}</small>}</label>
      <div className="form-row">
        <label>로그인 아이디<input {...register('loginId')} placeholder="영문·숫자 4자 이상" />{errors.loginId && <small className="field-error">{errors.loginId.message}</small>}</label>
        <label>닉네임<input {...register('nickname')} placeholder="이웃에게 보일 이름" />{errors.nickname && <small className="field-error">{errors.nickname.message}</small>}</label>
      </div>
      <label>비밀번호<input type="password" {...register('password')} placeholder="대·소문자, 숫자, 특수문자 포함 10자 이상" />{errors.password && <small className="field-error">{errors.password.message}</small>}</label>
      <label>주 활동 지역 <span className="optional">선택</span><input {...register('region')} placeholder="예: 서울 마포구" /></label>
      <label className="check-label agreement"><input type="checkbox" required /> <span><Link to="/terms">이용약관</Link>과 <Link to="/privacy">개인정보 처리방침</Link>에 동의합니다.</span></label>
      <button className="button primary wide large" disabled={isSubmitting}>{isSubmitting ? '가입 중…' : '회원가입'}</button>
      <p className="auth-switch">이미 계정이 있나요? <Link to="/login">로그인</Link></p>
    </form>
  )
}

function ForgotForm() {
  const [sent, setSent] = useState(false)
  const [error, setError] = useState('')
  const [devToken, setDevToken] = useState('')
  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const email = String(new FormData(event.currentTarget).get('email'))
    try {
      await ensureCsrf()
      await api.post('/auth/password/reset/request', { email })
      try {
        const { data } = await api.get<{ resetToken: string }>(`/dev/mailbox/${encodeURIComponent(email)}`)
        setDevToken(data.resetToken)
      } catch {
        // 운영 환경에는 개발용 메일함이 존재하지 않습니다.
      }
      setSent(true)
    } catch (requestError) {
      setError(errorMessage(requestError))
    }
  }
  return (
    <form className="auth-form" onSubmit={submit}>
      <div className="auth-title"><p className="eyebrow">RECOVERY</p><h2>비밀번호 찾기</h2><p>가입한 이메일로 일회용 재설정 안내를 보내드려요.</p></div>
      {sent ? <div className="success-panel"><Mail /><h3>안내를 확인해 주세요</h3><p>계정이 존재하면 재설정 안내가 Mock 메일함에 저장됩니다.</p>{devToken && <a className="button primary" href={`/reset-password#token=${encodeURIComponent(devToken)}`}>개발용 재설정 링크 열기</a>}<Link className="button secondary" to="/login">로그인으로</Link></div> : (
        <>
          {error && <div className="form-alert">{error}</div>}
          <label>이메일<input type="email" name="email" required placeholder="you@example.com" /></label>
          <button className="button primary wide large">재설정 안내 받기</button>
        </>
      )}
    </form>
  )
}

function ResetForm() {
  const location = useLocation()
  const [linkToken] = useState(() => new URLSearchParams(location.hash.slice(1)).get('token') || '')
  const navigate = useNavigate()
  const [error, setError] = useState('')
  useEffect(() => {
    if (linkToken) window.history.replaceState(null, '', `${location.pathname}${location.search}`)
  }, [linkToken, location.pathname, location.search])
  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    try {
      await ensureCsrf()
      await api.post('/auth/password/reset/confirm', {
        token: linkToken || form.get('token'),
        newPassword: form.get('newPassword'),
      })
      navigate('/login')
    } catch (requestError) {
      setError(errorMessage(requestError))
    }
  }
  return (
    <form className="auth-form" onSubmit={submit}>
      <div className="auth-title"><p className="eyebrow">NEW PASSWORD</p><h2>새 비밀번호 설정</h2></div>
      {error && <div className="form-alert">{error}</div>}
      {!linkToken && <label>재설정 토큰<input name="token" required /></label>}
      <label>새 비밀번호<input type="password" name="newPassword" required minLength={10} /></label>
      <button className="button primary wide large">비밀번호 변경</button>
    </form>
  )
}
