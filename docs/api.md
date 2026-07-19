# API

개발용 전체 Docker에서 Swagger UI는 `http://localhost/swagger-ui.html`, OpenAPI JSON은 `http://localhost/v3/api-docs`입니다. `prod` 프로필에서는 둘 다 비활성화됩니다. 로컬 백엔드 직접 실행 시 포트는 `8080`입니다.

## 공통 규칙

- API 접두사는 `/api`입니다. 현재 호환 버전은 v1이며, 파괴적 변경 시 `/api/v2`로 분리하고 기존 버전의 폐기 일정을 응답 헤더와 릴리스 노트에 공지합니다.
- 인증은 `TINYSESSION` HttpOnly 쿠키를 사용합니다. 브라우저 변경 요청은 `XSRF-TOKEN` 쿠키 값을 `X-XSRF-TOKEN` 헤더에 전송합니다.
- 결제 생성은 16~100자의 `Idempotency-Key` 헤더가 필요합니다.
- 페이지 응답은 Spring `Page`의 `content`, `number`, `size`, `totalElements`, `totalPages`를 사용합니다.
- 정렬·상태·대상 유형은 서버 허용 목록 또는 Enum으로 변환하며 원문을 동적 SQL에 넣지 않습니다.
- 날짜는 ISO-8601 UTC, 금액은 원 단위 정수입니다.

## 주요 리소스

| 경로 | 설명 | 공개 여부 |
|---|---|---|
| `/api/auth/**` | 가입, 로그인, 로그아웃, 세션, 비밀번호 재설정 | 일부 공개 |
| `/api/users/**` | 프로필, 차단, 비밀번호, 탈퇴, 본인 인증 | 공개 조회/회원 변경 |
| `/api/categories/**` | 카테고리 | 공개 조회 |
| `/api/products/**` | 상품 CRUD, 검색, 상태, 이미지 | 공개 조회/소유자 변경 |
| `/api/favorites/**` | 찜 추가·삭제·목록 | 회원 |
| `/api/chat/**` | 1:1 방·메시지·STOMP | 참여자 |
| `/api/public-chat/**` | 공개 채널·메시지 | 회원 |
| `/api/transactions/**` | 구매 요청과 상태 전이 | 거래 당사자 |
| `/api/payments/**` | Mock/토스 TEST 준비·승인·조회·전액 환불·Webhook | 구매자/당사자/Webhook |
| `/api/deliveries/**` | 배송지·송장·직거래 | 거래 당사자 |
| `/api/reviews/**` | 후기·평점 | 공개 조회/완료 거래 당사자 |
| `/api/reports/**`, `/api/disputes/**` | 신고·분쟁 | 회원·당사자 |
| `/api/notifications/**` | 알림과 설정 | 본인 |
| `/api/recommendations/**` | 추천·최근 본 상품·가격 범위 | 회원 |
| `/api/admin/**` | 운영 통계와 관리 | 관리자 |

## 오류 형식

```json
{
  "timestamp": "2026-07-17T00:00:00Z",
  "status": 400,
  "code": "INVALID_REQUEST",
  "message": "요청 값이 올바르지 않습니다.",
  "fieldErrors": [{ "field": "price", "message": "가격은 1원 이상이어야 합니다." }],
  "requestId": "a-request-id"
}
```

## 결제 Webhook

토스 테스트 결제 API는 `POST /api/payments/toss/prepare`, `POST /api/payments/toss/confirm`, `POST /api/payments/toss/fail`, `GET /api/payments/{paymentId}`입니다. 준비 API의 금액·주문번호·고객 키만 SDK v2 요청에 사용하며, 성공 Callback 값은 서버 저장 금액과 거래 구매자를 다시 검증한 뒤에만 승인합니다.

Mock Webhook은 `POST /api/payments/webhooks/mock`이며 본문은 아래와 같습니다.

```json
{
  "providerEventId": "evt_mock_001",
  "paymentId": 1,
  "providerPaymentId": "mock_payment_001",
  "transactionId": 10,
  "amount": 50000,
  "eventType": "PAYMENT_CONFIRMED"
}
```

`X-Payment-Signature`는 `providerEventId:paymentId:providerPaymentId:transactionId:amount:eventType` 문자열을 `APP_PAYMENT_WEBHOOK_SECRET`로 HMAC-SHA256한 소문자 hex 값입니다. 이벤트 ID와 payload hash를 함께 검증하고, 결제의 Provider ID·거래 ID·서버 금액·허용 상태 전이가 일치할 때만 Mock 결제 상태를 갱신합니다.

토스 일반 결제 Webhook은 `POST /api/payments/webhooks/toss`이며 `PAYMENT_STATUS_CHANGED`만 허용합니다. 공식 일반 결제 Webhook에는 서명이 없으므로 Mock HMAC을 적용하지 않습니다. `tosspayments-webhook-transmission-id`로 중복을 막고, 본문의 `paymentKey`로 토스 조회 API를 다시 호출해 주문번호·금액·상태가 모두 일치할 때만 내부 상태를 반영합니다.
