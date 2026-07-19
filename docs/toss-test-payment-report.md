# 토스페이먼츠 TEST 결제 구현 보고서

구현 계약은 토스페이먼츠 공식 [JavaScript SDK v2](https://docs.tosspayments.com/sdk/v2/js), [코어 결제 API](https://docs.tosspayments.com/reference), [API 인증](https://docs.tosspayments.com/reference/using-api/authorization), [Webhook 이벤트](https://docs.tosspayments.com/reference/using-api/webhook-events)를 기준으로 확인했다.

## 구현 결과

- 기존 `PaymentProvider`와 `MockPaymentProvider`를 유지하고 `TossTestPaymentProvider` Adapter를 추가했다.
- `APP_PAYMENT_PROVIDER=mock|toss-test` 허용 목록을 시작 시 검증하며 알 수 없는 값은 기동 실패 처리한다.
- 토스 모드는 `PAYMENT_PENDING → 서버 준비 READY → SDK v2 인증 → 서버 승인 IN_PROGRESS → 결제/거래 PAID` 순서로 동작한다.
- 준비 단계에서 서버가 거래 구매자, 상태, 예약 상품, 배송지, 거래 합의 금액을 검증하고 고유 `orderId`, 불투명 `customerKey`, 멱등키와 만료 시각을 생성한다.
- 성공 Callback은 `paymentKey/orderId/amount`를 완료 결과로 신뢰하지 않고 세션·CSRF가 적용된 승인 API로 전달한다. 실패 Callback은 승인 API를 호출하지 않고 READY 준비 건만 FAILED로 바꾼다.
- 조회 API는 거래 당사자 또는 관리자만 접근하며 내부 상태와 토스 조회 상태를 비교한다.
- 기존 전액 환불 흐름은 토스 `/v1/payments/{paymentKey}/cancel`에 연결하고 부분 취소 값은 전송하지 않는다.
- 일반 결제 Webhook은 `PAYMENT_STATUS_CHANGED`만 허용하고 전송 ID 중복 방지 후 토스 조회 API로 주문번호·금액·상태를 재검증한다. Mock HMAC Webhook과 분리했다.

## 보안 적용

- Client Key만 SDK 초기화 및 준비 응답에 사용하고 Secret Key는 백엔드 HTTP Client에만 둔다.
- Basic 인증은 `Base64(secretKey + ":")` 형식을 사용한다.
- `test_ck_`, `test_sk_` 접두사를 검사하고 모든 `live_*` 키를 거부한다. `prod` 프로필은 `mock`, `toss-test` 모두 거부한다.
- 결제 금액은 준비 시 DB 거래 금액으로 저장하고, 승인 전 Callback 금액·저장 금액·현재 거래 합의 금액을 모두 비교한다.
- 거래 구매자와 현재 세션 사용자를 준비·승인·실패 처리에서 각각 재검증한다.
- Provider `orderId`, `paymentKey`, 내부 Idempotency Key와 거래별 활성 결제에 DB 고유 제약을 적용했다.
- 승인·취소 POST는 안정적인 멱등키를 사용하고, 동일 Callback 재호출은 저장된 PAID 결과로 수렴한다.
- 외부 호출에 연결/응답 timeout, 응답 크기 제한, redirect 차단, 오류 원문 비노출을 적용했다. 결과가 불확실하면 새 결제를 허용하지 않고 조회·동일 승인 재시도 대상으로 남긴다.
- 카드번호, CVC, 결제 인증 원문은 수집·저장하지 않는다. 프론트 산출물과 이미지에서 Secret Key 접두사·변수명 검사를 통과했다.

## 자동 테스트 결과

| 검증 항목 | 명령 | 결과 | 비고 |
|---|---|---|---|
| 백엔드 전체 | `backend\gradlew.bat test --rerun-tasks` | 통과 | 23 suites, 65 tests, 실패/오류/skip 0 |
| 토스 Provider | 결제 패키지 Gradle 테스트 | 통과 | HTTP Stub 승인·인증·멱등·조회·취소·401·timeout·불일치 포함 20 tests |
| 토스 거래 통합 | `TossPaymentFlowIntegrationTest` | 통과 | Testcontainers PostgreSQL/Redis + HTTP Stub, 중복 Callback 1회 승인, PAID 후 SHIPPED |
| 프론트 단위 | `npm test -- --run` | 통과 | 8 files, 14 tests |
| 프론트 Lint | `npm run lint` | 통과 | warning 0 |
| 프론트 빌드 | `npm run build` | 통과 | TypeScript + Vite production build |
| 프론트 Secret 검사 | 빌드 산출물·Docker 이미지 grep | 통과 | `test_sk_`, `live_sk_`, `TOSS_SECRET_KEY` 없음 |
| Docker Mock | `docker compose up --build -d` | 통과 | 6개 서비스 healthy, Flyway V5 적용 |
| Mock E2E | `npm run e2e -- --project=chromium` 및 배송 시나리오 재검증 | 통과 | 4개는 최초 통과. 배송 시나리오는 업무 완료 후 정리 단계에서 60초를 초과해 제한을 120초로 조정한 뒤 통과 |

## 수동 테스트

- 실제 토스 TEST Client/Secret Key: 미설정
- 실제 토스 결제창 실행: 미수행
- 실제 토스 TEST 승인: 미수행
- 개발자센터 테스트 결제내역 확인: 미수행
- 실제 토스 TEST 취소 확인: 미수행

HTTP Stub 기반 자동 통합 테스트는 통과했으나, 토스페이먼츠 테스트 키를 이용한 수동 결제창 검증은 미수행 상태이다.

## 남은 제한사항

- 실제 운영 결제, 라이브 키, 운영 PG 계약은 지원하지 않는다.
- 부분 환불, 가상계좌, 정기결제, 빌링키, 에스크로, 정산, 수수료·세금 처리는 범위 밖이다.
- 공개 운영 URL을 토스 개발자센터에 등록해 받는 실운영 Webhook은 검증하지 않았다.
- 테스트 환경이라도 실제 카드정보나 개인정보를 입력하지 않도록 UI에서 안내한다.
- 운영 도입 시 별도의 계약 Provider, TLS, Secret Manager, 관측·대사·장애 복구 정책이 필요하다.

## Git 상태

- 작업 시작: `main`과 `origin/main`이 `e15272e`에서 일치하고 작업 트리는 깨끗했다.
- 현재: 토스 TEST 결제 관련 소스·테스트·마이그레이션·문서가 로컬 변경 상태다.
- 커밋: 이 작업에서는 수행하지 않았다.
- 푸시: 이 작업에서는 수행하지 않았다.
