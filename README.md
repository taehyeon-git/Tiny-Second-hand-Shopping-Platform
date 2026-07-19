# 다시마켓 (Tiny Second-hand Shopping Platform)

상품 등록부터 검색, 1:1·공개 채팅, 구매 요청, Mock/토스페이먼츠 테스트 결제, 배송·직거래, 구매 확정, 후기, 신고와 관리자 처리까지 한 저장소에서 실행하는 한국어 중고거래 플랫폼입니다. 외부 자격증명 없이 Mock으로 전체 핵심 흐름을 확인할 수 있고, 결제·메일·본인 인증은 교체 가능한 Provider 인터페이스로 분리했습니다.

## 주요 기능

- Redis 서버 세션 기반 회원가입·로그인·로그아웃, 비밀번호 재설정, 프로필, 차단, 탈퇴
- 상품 CRUD, JPEG/PNG 검증·썸네일·MinIO/로컬 저장, 검색·필터·거리·정렬·찜
- 상품별 1:1 채팅과 전체/지역/카테고리 공개 채팅(STOMP WebSocket)
- 구매 요청, 판매자 수락/거절, 비관적 잠금, 상태 전이 이력, 중복 수락 방지
- 서버 금액 검증, Idempotency Key, Mock/토스 테스트 Provider, Webhook 재검증, 전액 환불 이력
- 암호화된 배송지, 송장, 직거래 일정, 구매 확정, 상호 후기와 평점
- 신고·분쟁·알림, 위험 점수, 금지 키워드, 관리자 제재·감사 로그·통계
- 규칙 기반 추천·가격 범위, Mock 본인 인증, 개발용 Mailbox

## 기술 스택

- Backend: Java 21, Spring Boot 3.5, Security, JPA, WebSocket, Redis Session, Flyway, PostgreSQL, MinIO, OpenAPI, Actuator
- Frontend: React 19, TypeScript, Vite, React Router, TanStack Query, React Hook Form, Zod, Axios, Zustand
- Test/Infra: JUnit 5, Testcontainers, Vitest, Testing Library, Playwright, Docker Compose, Nginx

## 구조

```text
backend/                 Spring Boot 기능별 패키지와 Flyway
frontend/                React 애플리케이션, 단위/E2E 테스트
infrastructure/nginx/    API·WebSocket·SPA 리버스 프록시
docs/                    아키텍처, ERD, 보안, 운영 문서
docker-compose.yml       개발용 전체 실행(Mock Provider·dev 시드 기본)
docker-compose.dev.yml   PostgreSQL·Redis·MinIO만 실행
```

## 사전 요구사항

- 전체 Docker 실행: Docker Desktop 및 Docker Compose v2
- 로컬 실행: JDK 21, Node.js 20 이상, Docker(인프라 및 Testcontainers)

## 환경변수

```powershell
Copy-Item .env.example .env
```

개발 기본값으로도 실행됩니다. `docker-compose.yml`은 로컬 검증 전용이며 기본 프로필은 `docker,dev`입니다. 운영에서는 `SPRING_PROFILES_ACTIVE=prod`와 계약된 Provider를 지정하고 DB/Redis/MinIO 비밀번호, `APP_ENCRYPTION_KEY`, `APP_PAYMENT_WEBHOOK_SECRET`을 32자 이상의 무작위 값으로 바꾸며 `APP_COOKIE_SECURE=true`와 HTTPS를 사용하십시오. Mock 결제·Mock 본인인증·Console 메일, 기본 비밀값 또는 개발 시드가 남아 있으면 `prod` 프로필은 기동을 거부합니다. `.env`는 커밋하지 않습니다.

## 결제 방식

기본 개발 환경은 실제 외부 API를 호출하지 않는 Mock 결제를 사용합니다.

```dotenv
APP_PAYMENT_PROVIDER=mock
```

토스페이먼츠 개발자센터에서 발급한 **TEST 키**가 있으면 실제 돈이 청구되지 않는 SDK v2 테스트 결제창을 사용할 수 있습니다. [토스페이먼츠 개발자센터 API 키](https://developers.tosspayments.com/my/api-keys)에서 같은 상점의 테스트 클라이언트 키(`test_ck_`)와 테스트 시크릿 키(`test_sk_`)를 확인하고, 저장소에 커밋되지 않는 `.env`에만 입력하십시오.

```dotenv
APP_PAYMENT_PROVIDER=toss-test
TOSS_CLIENT_KEY=test_ck_...
TOSS_SECRET_KEY=test_sk_...
TOSS_API_BASE_URL=https://api.tosspayments.com
TOSS_SUCCESS_URL=http://localhost/payment/toss/success
TOSS_FAIL_URL=http://localhost/payment/toss/fail
```

Client Key는 브라우저 SDK 초기화에만 쓰이고, Secret Key는 백엔드 승인·조회·취소 호출에만 사용됩니다. 백엔드는 `live_*` 키를 항상 거부하며 `prod` 프로필에서는 `mock`과 `toss-test`를 모두 거부합니다. Secret Key는 API 응답, 프론트엔드 이미지·번들, 로그에 포함하지 않습니다.

토스 테스트 모드의 거래 순서는 `판매자 수락 → 배송 거래라면 구매자 배송지 등록 → 서버 결제 준비 → 테스트 결제창 인증 → 성공 Callback → 서버 승인 및 금액 재검증 → PAID → 송장/직거래`입니다. 화면 안내대로 실제 카드정보나 개인정보는 입력하지 마십시오.

## 실행 방법

### 전체 Docker 실행

```powershell
docker compose up --build
```

Mock 모드는 추가 키 없이 위 명령을 사용합니다. 토스 테스트 모드는 `.env`에 위 테스트 키를 넣고 `APP_PAYMENT_PROVIDER=toss-test`로 바꾼 뒤 같은 명령으로 이미지를 다시 빌드합니다. Vite Client Key는 빌드 시 전달되므로 Provider나 키를 바꾼 뒤에는 프론트 이미지를 다시 빌드해야 합니다.

백그라운드는 `docker compose up --build -d`, 종료는 `docker compose down`입니다. 데이터 볼륨까지 지우려면 데이터 손실을 이해한 경우에만 `docker compose down -v`를 사용하십시오.

### Docker 없이 애플리케이션 실행

인프라만 먼저 실행합니다.

```powershell
docker compose -f docker-compose.dev.yml up -d
cd backend
.\gradlew.bat bootRun --args="--spring.profiles.active=dev"
```

다른 터미널에서:

```powershell
cd frontend
npm install
npm run dev
```

로컬 프런트는 `http://localhost:5173`, 백엔드는 `http://localhost:8080`입니다.

Docker 없이 토스 TEST 결제창을 확인하려면 `frontend/.env.local`에 `VITE_TOSS_CLIENT_KEY=test_ck_...`를 설정하십시오. Docker Compose는 루트 `.env`의 `TOSS_CLIENT_KEY`를 프런트 빌드 인자로 전달합니다.

## 테스트

```powershell
cd backend
.\gradlew.bat test

cd ..\frontend
npm run lint
npm test -- --run
npm run build
npx playwright install chromium
npm run e2e -- --project=chromium
```

백엔드 통합 테스트는 Testcontainers로 PostgreSQL과 Redis를 기동하므로 Docker가 필요합니다. 자세한 범위는 [테스트 문서](docs/testing.md)를 참고하십시오.

토스 자동 테스트는 JDK HTTP Stub만 호출하며 실제 토스 API를 호출하지 않습니다. 실제 TEST 키가 있을 때의 수동 검증 절차는 다음과 같습니다.

1. 판매자와 구매자를 서로 다른 브라우저 프로필로 로그인합니다.
2. 상품 등록, 구매 요청, 판매자 수락을 진행합니다.
3. 배송 거래는 구매자가 배송지를 먼저 등록합니다.
4. `토스 TEST 결제`를 눌러 테스트 결제창 인증을 진행합니다.
5. 성공 Redirect에서 서버 승인 완료와 거래 `PAID` 상태를 확인합니다.
6. 토스페이먼츠 개발자센터의 테스트 결제내역에서 주문을 확인합니다.
7. 기존 거래 취소·환불 절차로 전액 테스트 취소를 확인합니다.

## 개발 계정

| 역할 | 이메일 또는 로그인 ID | 비밀번호 |
|---|---|---|
| 관리자 | `admin@example.com` / `admin` | `Admin1234!` |
| 판매자 | `seller@example.com` / `seller` | `Seller1234!` |
| 구매자 | `buyer@example.com` / `buyer` | `Buyer1234!` |

계정과 샘플 상품·채팅·거래·후기·신고는 `dev` 프로파일에서 빈 데이터베이스에만 생성됩니다.

판매자와 구매자를 동시에 테스트할 때 같은 브라우저 프로필의 탭들은 로그인 쿠키를 공유합니다. 판매자는 `http://localhost`, 구매자는 `http://127.0.0.1`로 접속하거나 서로 다른 브라우저 프로필을 사용하십시오. 앱은 탭의 사용자와 실제 서버 세션이 달라지면 채팅 전송·거래 수락 같은 변경 작업을 실행하지 않고 세션 변경 안내를 표시합니다.

## 접속 주소

- 서비스: http://localhost/
- 상품: http://localhost/products
- 채팅: http://localhost/chat
- 공개 채팅: http://localhost/public-chat
- 관리자: http://localhost/admin
- Swagger UI: http://localhost/swagger-ui.html
- OpenAPI JSON: http://localhost/v3/api-docs
- Backend health: http://localhost/actuator/health
- Nginx health: http://localhost/healthz
- MinIO Console: http://localhost:9001 (`tiny-market` / `.env`의 `MINIO_ROOT_PASSWORD`)
- 개발 Mailbox: `GET http://localhost/api/dev/mailbox/{가입 이메일}` (`dev` 전용)

## 보안 주의사항

서버 세션·CSRF 쿠키·BCrypt cost 12·객체/STOMP 목적지 권한·계정 상태 기반 세션 폐기·Redis Rate Limit·파일 시그니처/픽셀 검증·배송지 AES-GCM 암호화·비공개 신고 첨부·CSP를 적용했습니다. 카드번호/CVC는 수집하거나 저장하지 않습니다. 개발 계정, Mock Provider와 기본 비밀값은 운영에서 사용할 수 없고 MinIO 버킷은 익명 접근을 끈 채 백엔드를 통해 제공합니다. 자세한 내용은 [보안 문서](docs/security.md)를 확인하십시오.

## 알려진 제한사항

- 결제는 Mock과 토스페이먼츠 TEST 전용입니다. 실제 금액 결제, 라이브 키, 부분 환불, 정산, 에스크로와 운영 PG 계약은 지원하지 않습니다.
- 토스 일반 결제 Webhook DTO·허용 이벤트·전송 ID 중복 방지·결제 조회 재검증은 구현했지만, 공개 운영 URL 등록과 실운영 Webhook 수신은 범위 밖입니다.
- 거리 검색은 PostGIS 없이 위·경도 bounding box 근사값을 사용합니다.
- WebSocket 브로커는 단일 인스턴스용 Spring simple broker입니다. 다중 인스턴스 운영은 외부 STOMP broker 또는 Redis fan-out으로 교체해야 합니다.
- 개발 시드 이미지는 외부 Unsplash URL을 사용합니다. 직접 업로드한 파일은 MinIO/로컬 저장소를 사용합니다.
- 직거래 일정 변경·취소·자동 만료는 기존 API가 없어 제공하지 않습니다. 거래 완료 후 일정 위치는 API 응답에서 숨깁니다.
- 관리자용 전체 배송지 상세 조회 API는 제공하지 않습니다. 향후 법적·운영 필요로 추가할 경우 별도 권한과 조회 감사 로그가 필요합니다.
- 운영 배포 전 TLS 종료, 비밀 관리 시스템, 사설 MinIO 정책, 백업·복구, 로그 수집 및 악성 이미지 스캐너를 구성해야 합니다.

## 문서

- [아키텍처](docs/architecture.md)
- [요구사항 추적](docs/requirements.md)
- [ERD](docs/erd.md)
- [API](docs/api.md)
- [보안](docs/security.md)
- [거래 상태](docs/transaction-state.md)
- [테스트](docs/testing.md)
- [운영](docs/operations.md)
- [토스페이먼츠 TEST 결제 구현 보고서](docs/toss-test-payment-report.md)
