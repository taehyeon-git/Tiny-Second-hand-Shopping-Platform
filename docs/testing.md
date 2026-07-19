# 테스트

## 명령

```powershell
cd backend
.\gradlew.bat test

cd ..\frontend
npm run lint
npm test -- --run
npm run build

# 전체 Docker가 실행 중인 상태에서
npx playwright install chromium
npm run e2e -- --project=chromium
```

## 백엔드 범위

- 단위: 비밀번호 정책, 운영 설정 차단, 프록시 IP·Redis 장애 Rate Limit, 이미지 확장자/MIME/signature/크기와 실패 정리, 거래 상태 그래프, Mock/토스 TEST 결제·Webhook 검증
- 통합: 가입·로그인, Flyway 제약, 상품·검색·이미지, 채팅, 구매 요청·수락, 배송지 등록·수정과 역할별 필드, Mock 결제, HTTP Stub 토스 준비·승인·중복 Callback·배송, 배송/직거래, 구매 확정, 후기, 신고·관리자 처리
- 세션: 같은 쿠키 영역에서 로그인 계정이 교체되어도 이전 화면의 사용자로 채팅·거래 변경을 실행하지 않음
- 보안: 인증/CSRF/RBAC/객체 권한, SQL Injection 형태 입력, XSS, 파일 시그니처, 금액 조작, 배송지 접근
- 동시성: 동일 상품 요청 동시 수락과 동일 Idempotency Key의 동시 결제가 하나의 결과로 수렴

`CoreFlowIntegrationTest`와 `ConcurrencyIntegrationTest`는 Testcontainers의 PostgreSQL 16과 Redis 7에서 실행되어 H2와 실제 DB의 차이를 피합니다.

`TossTestPaymentProviderTest`는 로컬 HTTP Stub으로 Basic 인증(`secretKey:`), 승인 본문, 멱등키, 조회, 전액 취소, 401, 타임아웃, 응답 불일치를 검증합니다. `TossPaymentFlowIntegrationTest`도 Stub만 사용하므로 자동 테스트에서 실제 토스 API나 실제 금전을 사용하지 않습니다.

## 프런트엔드 범위

- ProductCard 상태·가격 렌더링
- 인증 및 관리자 라우트 가드
- 날짜·금액·상태 표시 유틸리티
- 구매/판매 거래 역할 필터
- 토스 SDK v2 호출 파라미터, 성공/실패 Callback, 승인 로딩·성공·실패
- Playwright 일반 거래, 신고 처리, 접근 통제, 세션 계정 충돌, 채팅 화면 하단 레이아웃 시나리오

## E2E 시나리오

1. 일반 거래: 판매자 상품 등록 → 구매자 검색/채팅/요청 → 판매자 수락 → 배송지 등록 → 결제 → 송장 등록·배송 → 구매 확정/후기
2. 신고 처리: 구매자 신고 → 관리자 검토·숨김·사유 입력 → 결과 확인
3. 접근 통제: 타인 상품/채팅 접근과 일반 회원 관리자 접근 거부
4. 토스 Stub 통합: 상품 → 요청/수락 → 배송지 → 결제 준비 → Callback 승인 모의 → `PAID` → 송장 발송

E2E는 각 계정으로 로그인하며 실행 전에 개발 시드가 존재해야 합니다. 데이터가 이전 실행에서 변경되어 재현이 어려우면 별도 E2E용 Compose 프로젝트/DB 볼륨을 사용하거나 테스트가 생성한 고유 제목을 기준으로 정리하십시오.

## 수동 Smoke Check

```powershell
Invoke-WebRequest http://localhost/healthz
Invoke-RestMethod 'http://localhost/api/products?size=1'
Invoke-RestMethod http://localhost/actuator/health
docker compose ps
```

모든 서비스가 `healthy`, health 응답이 `UP`, 상품 JSON이 반환되어야 합니다. 이미지 업로드와 WebSocket은 브라우저 네트워크 탭에서 `/api/products/{id}/images` 2xx 및 `/ws` 연결을 확인합니다.
