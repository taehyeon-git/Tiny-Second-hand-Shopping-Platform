import { ArrowLeft, Home, LockKeyhole, SearchX, ServerCrash } from 'lucide-react'
import { Link } from 'react-router-dom'

export function StaticPage({ type }: { type: 'terms' | 'privacy' }) {
  const privacy = type === 'privacy'
  return (
    <div className="page-container document-page">
      <header className="page-heading">
        <p className="eyebrow">POLICY</p>
        <div><h1>{privacy ? '개인정보 처리방침' : '이용약관'}</h1><p>시행일: 2026년 7월 17일</p></div>
      </header>
      {privacy ? (
        <>
          <section><h2>1. 최소한의 정보만 수집합니다</h2><p>회원가입에는 이메일, 로그인 아이디, 닉네임을 사용합니다. 배송지는 해당 거래의 구매자와 판매자에게만 제한적으로 제공하며 암호화하여 저장합니다.</p></section>
          <section><h2>2. 안전하게 보관합니다</h2><p>비밀번호는 복구할 수 없는 안전한 해시로 저장합니다. 카드번호, 계좌 비밀번호, CVC 같은 결제수단 정보는 플랫폼에 저장하지 않습니다.</p></section>
          <section><h2>3. 필요한 기간만 보관합니다</h2><p>회원 탈퇴 시 로그인 정보는 비식별 처리합니다. 거래, 결제, 신고, 감사 기록은 분쟁 대응과 법적 의무 이행에 필요한 기간 동안 제한적으로 보관합니다.</p></section>
          <section><h2>4. 조회도 기록합니다</h2><p>운영자가 개인정보가 포함된 거래 정보를 확인할 때는 작업자와 사유를 감사 로그에 기록합니다.</p></section>
        </>
      ) : (
        <>
          <section><h2>1. 서비스의 목적</h2><p>다시마켓은 회원 간 중고 물품의 정보 교환과 거래 절차를 지원합니다. 실제 상품 상태와 거래 조건은 판매자가 정확하게 제공해야 합니다.</p></section>
          <section><h2>2. 안전 거래 의무</h2><p>외부 결제나 메신저로 유도하거나 금지 물품을 판매할 수 없습니다. 위험 거래가 의심되면 콘텐츠가 임시 숨김 처리되고 관리자 검토를 받을 수 있습니다.</p></section>
          <section><h2>3. 결제와 환불</h2><p>결제 금액은 클라이언트 입력이 아닌 거래의 확정 가격을 기준으로 합니다. 취소와 환불은 거래 상태와 배송 진행 여부에 따라 제한될 수 있습니다.</p></section>
          <section><h2>4. 신고와 제재</h2><p>신고 횟수만으로 자동 영구 제재하지 않습니다. 운영자가 증거와 이력을 검토하고, 처리 사유와 변경 전후 상태를 기록합니다.</p></section>
        </>
      )}
    </div>
  )
}

export function NotFoundPage() {
  return (
    <div className="error-page">
      <span><SearchX /></span><p className="eyebrow">404</p><h1>길을 잠깐 잃었어요.</h1>
      <p>찾으시는 페이지가 이동했거나 더 이상 존재하지 않습니다.</p>
      <Link className="button primary" to="/"><Home size={18} /> 홈으로 돌아가기</Link>
    </div>
  )
}

export function ErrorPage({ code }: { code: '403' | '500' }) {
  const denied = code === '403'
  return (
    <div className="error-page">
      <span>{denied ? <LockKeyhole /> : <ServerCrash />}</span><p className="eyebrow">{code}</p>
      <h1>{denied ? '이 페이지에 접근할 수 없어요.' : '잠시 문제가 생겼어요.'}</h1>
      <p>{denied ? '현재 계정에는 필요한 권한이 없습니다.' : '요청을 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.'}</p>
      <Link className="button primary" to="/"><ArrowLeft size={18} /> 안전한 곳으로</Link>
    </div>
  )
}
