# 실행 및 검증 결과 요약

## 1. 검증 기준

| 항목 | 값 |
|---|---|
| 검증일 | 2026-07-19 (KST) |
| 작업 브랜치 | `main` |
| 검증 시작 커밋 | `667581950ae4bc41a0b32e6aed9e313da5c0646d` |
| 원격 기준 | `origin/main`과 동일, 시작 시 작업 트리 clean |
| 운영체제 | Windows |
| 호스트 Java | Eclipse Temurin OpenJDK 25.0.1 |
| 프로젝트 Java | Java 21 (`sourceCompatibility`, 컨테이너 21.0.11) |
| Gradle | Wrapper 9.2.1 |
| Node.js / npm | 24.18.0 / 11.16.0 |
| Docker / Compose | 29.5.3 / v5.1.4 |

이 문서는 보고서 작성 시점의 재현 가능한 실행 결과를 고정한다. 테스트 수치는 아래 명령의 최종 성공 실행을 기준으로 하며, 실제 외부 결제나 운영 환경 검증으로 확대 해석하지 않는다.

## 2. 명령별 결과

| 영역 | 명령 또는 점검 | 결과 | 관측값 |
|---|---|---|---|
| Git | `git status --short --branch` | PASS | `main...origin/main`, 시작 시 변경 없음 |
| Git | `git rev-parse HEAD`, `git rev-parse origin/main` | PASS | 양쪽 모두 `667581950ae4bc41a0b32e6aed9e313da5c0646d` |
| GitHub | GitHub 공개 API로 저장소 메타데이터 조회 | PASS | public, default branch `main`, pushed at `2026-07-19T09:28:44Z` |
| 백엔드 | `./gradlew clean test` | PASS | 23 suites, 65 tests, 실패 0, 오류 0, 건너뜀 0, Gradle 2분 19초 |
| 백엔드 | `./gradlew build` | PASS | BUILD SUCCESSFUL, 3초 |
| 프런트 | `npm ci` | PASS | 323 packages 추가, 324 packages 감사, 취약점 0 |
| 프런트 | `npm run lint` | PASS | ESLint 오류·경고 0 (`--max-warnings 0`) |
| 프런트 | `npm run test -- --run` | PASS | 8 files, 14 tests, 실패 0, 6.27초 |
| 프런트 | `npm run build` | PASS | Vite 7.3.6, 2,035 modules, 3.79초 |
| Compose | `docker compose config --quiet` | PASS | 구성 구문 및 변수 치환 확인 |
| Compose | `docker compose build` | PASS | backend·frontend 이미지 빌드 성공 |
| Compose | `docker compose up -d --force-recreate` | PASS | 장기 실행 6개 서비스 healthy, `minio-init` exit 0 |
| 스모크 | `GET http://localhost/healthz` | PASS | HTTP 200 |
| 스모크 | `GET /actuator/health` | PASS | `UP` |
| 스모크 | `GET /api/products?size=1` | PASS | 응답 상품 1개, 당시 전체 4개 |
| 스모크 | `GET /` | PASS | SPA HTTP 200 |
| 보안 헤더 | 루트 응답 헤더 검사 | PASS | CSP, `nosniff`, `DENY`, Referrer-Policy, Permissions-Policy 확인 |
| 브라우저 E2E | `npm run e2e -- --project=chromium` | PASS | 5/5, 실패 0, 재시도 0, 전체 46.3초 |
| 비밀정보 | 추적 파일·고위험 토큰 패턴 검사 | PASS | 실제 키·개인 키 파일 미검출; 테스트 키 패턴은 테스트 fixture 4곳만 존재 |

## 3. 백엔드 테스트 범위

백엔드 테스트는 JUnit XML 집계 기준 23개 테스트 스위트, 65개 테스트다. 주요 검증 범위는 다음과 같다.

- 회원가입·로그인·비밀번호 강도·비밀번호 재설정·회원 탈퇴 후 세션 폐기
- 계정 상태와 세션 버전, 다른 탭 사용자 불일치 감지
- 상품 등록·검색·상태·가격·썸네일 조회
- 구매 요청 수락 동시성, 거래 상태 전이, 분쟁 복귀·완료·환불
- 결제 전 배송지 필수, 배송지 판매자 비공개, Mock Webhook HMAC·중복·금액 검증
- 토스 TEST 준비·승인·조회·취소·Webhook 중복 방지·불확정 결과 처리
- STOMP 연결·구독·발행 권한, 제3자 채팅방 접근 차단
- 신고 첨부 파일 비공개 접근, 업로드 확장자·MIME·크기·차원 검증
- 신뢰 프록시·클라이언트 IP, 보호 API Rate Limit, 운영 설정 안전성 검사

통합 테스트 중 핵심 흐름·동시성·토스 결제 흐름은 Testcontainers의 PostgreSQL 16.9-alpine과 Redis 7.4.2-alpine을 사용한다.

## 4. 프런트엔드 및 E2E 테스트 범위

Vitest 14개 테스트는 인증 라우트와 관리자 접근 제어, 세션 사용자 불일치, 로그인 제출 이메일과 CSRF 처리, 상품 카드 접근성, 거래 필터, 토스 Callback 및 서버 금액 사용을 검증한다.

Playwright Chromium E2E 5개는 다음 시나리오를 실행했다.

| 시나리오 | 결과 | 실행 시간 |
|---|---:|---:|
| 접근 제어 | PASS | 21.3초 |
| 세션 사용자 식별 | PASS | 21.8초 |
| 신고 흐름 | PASS | 29.3초 |
| 직거래 전체 흐름 | PASS | 34.6초 |
| 배송 거래 전체 흐름 | PASS | 16.6초 |

Playwright 설정에는 Pixel 7 모바일 프로젝트가 있으나 이번 최종 검증은 Chromium 데스크톱 프로젝트만 실행했으므로 모바일 결과는 `NOT_RUN`이다.

## 5. Docker 실행 관찰

최초 `docker compose up -d`에서는 로컬에서 무시되는 `.env`가 `APP_PAYMENT_PROVIDER=toss-test`인 반면 테스트 키가 비어 있어 backend가 unhealthy가 되었다. 로그의 원인은 `TOSS_CLIENT_KEY must be a Toss Payments test client key.`였으며, 이는 잘못된 결제 설정을 시작 단계에서 거부하는 fail-fast 검증이 작동한 결과다.

보고서 검증은 실제 외부 키를 만들거나 기록하지 않고 로컬 `.env`의 Provider만 `mock`으로 바꾼 뒤 재실행했다. 이후 전체 스택이 정상 기동했고 backend 정상 기동 로그에서 Flyway 스키마 버전 5, 마이그레이션 최신 상태, 최근 오류 0건을 확인했다. 볼륨 삭제 명령은 실행하지 않았다.

## 6. 확인된 버전과 이미지

| 구성요소 | 버전 또는 이미지 |
|---|---|
| Spring Boot | 3.5.16 |
| React | 19.2.4 |
| Vite | 선언 `^7.3.1`, 실제 빌드 7.3.6 |
| PostgreSQL | 16.9 |
| Redis | 7.4.2 |
| MinIO | RELEASE.2025-04-22 |
| Nginx | 1.28.0 |

## 7. 범위와 해석 제한

- Mock 결제는 외부 결제망을 호출하지 않는 애플리케이션 테스트 Provider다.
- 토스 자동 테스트는 JDK HTTP Stub을 사용하며 실제 토스페이먼츠 서버를 호출하지 않는다.
- 보고서 작성 시점의 로컬 TEST 키가 비어 있어 실제 토스 TEST 결제창 수동 승인은 수행하지 않았다.
- 라이브 키, 실제 금액 청구, 정산, 에스크로, 부분 환불, 운영 Webhook 수신은 검증 범위가 아니다.
- `npm run test`와 `npm run build`의 최초 샌드박스 실행에서 자식 프로세스 생성이 `EPERM`으로 제한되었고, 동일 명령을 허용된 실행 환경에서 재실행해 위 성공 결과를 얻었다. 이는 애플리케이션 테스트 실패가 아니다.
