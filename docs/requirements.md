# 요구사항 추적

| 영역 | 구현 위치 | 핵심 확인 방법 |
|---|---|---|
| 인증·사용자 | `backend/.../auth`, `user`, `common/security` | 회원가입/로그인 통합 테스트, 세션·CSRF 보안 테스트 |
| 상품·검색·이미지 | `product`, `category`, `favorite`, `storage` | 상품 CRUD·검색·악성 업로드 테스트 |
| 1:1·공개 채팅 | `chat`, React `ChatPage`, `PublicChatPage` | 참여자 권한 테스트, STOMP 화면/E2E |
| 거래·동시성 | `trade`, `TradeStatusPolicy` | 전체 거래 통합 테스트, 동시 수락 테스트 |
| 결제·환불 | `payment` | Mock/토스 TEST, 서버 금액·Idempotency·HTTP Stub·Webhook 재조회 테스트 |
| 배송·직거래 | `delivery` | 당사자 접근, 암호화·마스킹, 구매 확정 테스트 |
| 후기·평점 | `review` | 완료 거래 자격 및 거래당 1회 제약 |
| 신고·분쟁 | `report` | 중복 신고, 위험도, 관리자 처리와 알림 |
| 관리자·감사 | `admin`, `audit` | ROLE_ADMIN 및 객체 권한, 변경 전후 감사 로그 |
| 추천·가격·위험 | `recommendation`, `security/FraudRiskService` | 규칙 기반 단위 테스트와 추천 API |
| UI | `frontend/src/pages`, `components` | Vitest, Playwright, 반응형 브라우저 확인 |
| 인프라·운영 | Compose, Nginx, Actuator | health check와 전체 Docker smoke test |

## 핵심 사용자 여정

1. 판매자가 로그인해 상품과 이미지를 등록합니다.
2. 구매자가 검색·필터 후 상품별 채팅과 구매 요청을 생성합니다.
3. 판매자가 요청 하나를 수락하면 나머지는 자동 거절되고 상품이 예약됩니다.
4. 택배 거래는 구매자가 배송지를 먼저 등록한 뒤 서버 설정에 따른 Mock 또는 토스 TEST 결제를 하고, 판매자가 송장을 등록해 발송합니다. 직거래는 결제 후 일정을 제안·수락합니다.
5. 배송/만남 후 구매 확정하면 거래·상품이 완료되고 양측이 후기를 작성합니다.
6. 사용자 신고·분쟁은 위험 점수와 함께 관리자 큐에 들어가며, 처리 사유·작업자·결과가 기록되고 알림이 발송됩니다.

## 정책

- 비회원은 공개 조회만 가능하며 쓰기 API는 인증이 필요합니다.
- 회원은 자신의 상품과 참여한 채팅/거래/배송만 변경·조회합니다.
- 관리 API는 서버에서 `ROLE_ADMIN`을 요구합니다.
- 숨김·삭제·판매 완료 상품은 새 구매 요청 대상이 아닙니다.
- 신고 횟수는 검토 우선순위 및 임시 숨김에만 사용하고 자동 영구 제재 근거로 사용하지 않습니다.
