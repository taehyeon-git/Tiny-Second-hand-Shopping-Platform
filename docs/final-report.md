# Tiny Second-hand Shopping Platform 최종 보고서

[GitHub 저장소](https://github.com/taehyeon-git/Tiny-Second-hand-Shopping-Platform)

---

## 초록

본 프로젝트는 사용자가 중고 상품을 등록하고 다른 사용자와 소통한 뒤 구매 요청, 결제, 배송 또는 직거래, 구매 확정과 후기 작성까지 수행할 수 있는 웹 기반 중고거래 플랫폼을 구현하는 것을 목적으로 하였다. 개인 간 거래는 상품 정보의 신뢰성뿐 아니라 사용자 인증, 거래 당사자별 권한, 결제 금액과 상태의 무결성, 배송지와 직거래 장소의 개인정보 보호, 사기·분쟁·신고 처리까지 함께 고려해야 한다. 이에 단순 게시판형 상품 CRUD를 넘어 거래의 전체 생명주기를 명시적인 상태로 관리하였다.

백엔드는 Java 21과 Spring Boot 3.5.16, Spring Security, Spring Session Redis, PostgreSQL, Flyway, MinIO를 사용하였다. 프런트엔드는 React 19.2.4, TypeScript, Vite, TanStack Query를 기반으로 구성하였고 Nginx와 Docker Compose로 전체 환경을 통합하였다. 결제는 외부 자격증명이 없어도 흐름을 재현할 수 있는 Mock Provider와 토스페이먼츠 SDK v2 TEST Provider를 분리하였다. Mock은 실제 결제망을 호출하지 않으며, 토스 자동 테스트 또한 실제 토스 서버가 아닌 로컬 HTTP Stub을 사용한다.

보안 측면에서는 서버 세션과 사이트 간 요청 위조(Cross-Site Request Forgery, CSRF) 방어, 객체 단위 접근 통제, WebSocket/STOMP 목적지 인가, 계정 상태 변경 시 세션 즉시 폐기, 업로드 파일의 실제 형식·크기·차원 검증, 신고 첨부 비공개 저장, 배송 개인정보 AES-GCM 암호화, 결제 서버 금액 검증과 멱등성, 데이터베이스 고유·CHECK 제약, 운영 환경의 안전하지 않은 기본값 fail-fast를 적용하였다. 이러한 통제는 OWASP Top 10을 참고해 검토하였으나 공식 준수 인증이나 전문 침투 테스트를 의미하지 않는다.

2026-07-19에 현재 `main`을 검증한 결과, 백엔드 JUnit 23개 스위트의 65개 테스트, 프런트엔드 Vitest 8개 파일의 14개 테스트, Playwright Chromium E2E 5개 시나리오가 모두 통과하였다. lint, 양쪽 production build, Docker Compose build/up, health와 API smoke도 성공하였다. 다만 실제 토스 TEST 키가 비어 있어 외부 TEST 결제창 수동 승인은 수행하지 않았고, 라이브 결제·정산·본인인증·운영 TLS·Secret Manager·자동 백업·다중 인스턴스 메시지 브로커는 범위에서 제외하였다.

---

## 목차

1. 프로젝트 개요
2. 요구사항 분석
3. 시스템 설계
4. 시스템 구현
5. 체크리스트 및 테스팅
6. 보안 약점 분석 및 개선
7. 유지보수 계획
8. 과제 요구사항 충족 결과
9. 프로젝트 결과 및 한계
10. 결론
11. 참고자료
12. 부록

---

# 1. 프로젝트 개요

## 1.1 개발 배경

중고거래 서비스는 판매자가 작성한 상품 정보와 구매자의 탐색을 연결하는 것에서 시작하지만, 실제 거래는 여러 주체와 상태를 포함한다. 구매자와 판매자는 상품별 채팅을 하고, 구매 요청을 수락하거나 거절하며, 거래 방식에 따라 결제 후 배송 또는 직거래를 수행한다. 거래가 중단되면 취소·환불·분쟁 처리가 필요하고, 신고와 운영 조치는 근거와 이력이 남아야 한다.

이 과정에서 타인의 채팅방·거래·배송지 접근, 같은 상품의 동시 수락, 클라이언트 결제 금액 조작, 중복 결제 Callback, 악성 이미지 업로드, 제재 이후 기존 세션 사용, 관리자 권한 오용이 주요 위험이 된다. 따라서 본 프로젝트는 기능 구현과 보안 통제를 별도 단계로 보지 않고, 요구사항·상태·권한·데이터 제약과 테스트를 함께 설계하였다.

## 1.2 개발 목적

- 중고거래의 등록·탐색·소통·거래·사후처리를 하나의 흐름으로 구현한다.
- 구매 요청부터 완료·취소·환불·분쟁까지 거래 생명주기를 명시적으로 관리한다.
- 사용자 역할뿐 아니라 자원 소유자와 거래 당사자를 기준으로 권한을 통제한다.
- 결제·개인정보·파일 업로드와 같은 고위험 경계를 서버에서 검증한다.
- Docker 기반으로 다른 개발 환경에서도 재현 가능한 실행 구조를 제공한다.
- 외부 결제·메일·본인인증 구현을 Provider 인터페이스 뒤에 분리한다.
- 단위·통합·동시성·프런트·E2E 테스트로 요구사항을 검증한다.

## 1.3 개발 범위

| 포함 범위 | 제외 또는 제한 범위 |
| --- | --- |
| 회원가입·로그인·프로필·차단·탈퇴 | 실제 본인인증 업체 계약과 운영 Adapter |
| 상품·다중 이미지·검색·필터·찜 | 전문 검색 엔진, 지도 API·정밀 거리 검색 |
| 상품별 1:1 채팅과 공개 채팅 | 다중 인스턴스 외부 STOMP broker |
| 구매 요청·수락·거절·취소·상태 이력 | 직거래 일정 변경·취소·자동 만료 |
| Mock 및 토스페이먼츠 TEST 결제 | 라이브 결제, 정산, 에스크로, 부분 환불 |
| 배송지·송장·수령과 직거래 일정 | 실제 택배사 API |
| 후기·평점·알림 | 푸시·SMS 상용 발송 계약 |
| 신고·첨부·분쟁·관리자·감사 로그 | 자동 영구 제재, 전문 사기 탐지 모델 |
| Docker Compose 개발/시연 환경 | 운영 TLS, Secret Manager, 자동 백업·중앙 관제 |

## 1.4 기대 효과

본 구현은 한 과제 안에서 요구사항 분석, 계층·데이터·상태 설계, 구현, 보안 검토, 테스트와 문서화를 연결하는 사례를 제공한다. Provider 구조를 통해 외부 자격증명 없이 전체 거래를 시연하면서도 향후 계약된 외부 서비스로 교체할 경계를 제시하였다.

---

# 2. 요구사항 분석

## 2.1 이해관계자와 권한

| 사용자 | 조회 | 등록·수정 | 거래 | 관리 |
| --- | --- | --- | --- | --- |
| 비회원 | 공개 상품·프로필·카테고리 | 불가 | 불가 | 불가 |
| 일반 회원 | 공개 정보와 본인/참여 자원 | 본인 프로필·상품·찜 | 거래 당사자로서 채팅·요청·결제·배송·후기·신고 | 불가 |
| 판매자 | 일반 회원 권한 포함 | 본인 상품·이미지 | 요청 수락·거절, 결제 후 송장, 직거래 일정 | 불가 |
| 구매자 | 일반 회원 권한 포함 | 본인 요청·배송지 | 구매 요청, 결제, 수령·구매 확정·후기 | 불가 |
| 관리자 | 운영상 필요한 사용자·상품·거래·신고 | 숨김·제재·분쟁 조치 | 분쟁·환불 상태 처리 | 관리자 기능과 감사 대상 작업 |
| 외부 Provider | 계약된 요청 범위 | 결제·메일·본인인증 결과 반환 | 내부 상태를 직접 변경하지 않음 | 없음 |
| 시스템 운영자 | 인프라·로그·설정 | 배포·백업·Secret | 애플리케이션 권한과 분리 | 운영 통제 책임 |

## 2.2 기능적 요구사항

| ID | 요구사항 | 사용자 | 우선순위 | 구현 근거 | 테스트 근거 | 결과 |
| --- | --- | --- | --- | --- | --- | --- |
| FR-AUTH-001 | 가입·로그인·로그아웃·비밀번호 변경/재설정 | 비회원·회원 | 필수 | `auth`, `common/security` | CoreFlow, PasswordPolicy | 충족 |
| FR-USER-001 | 프로필·차단·탈퇴·계정 상태 | 회원·관리자 | 중요 | `user`, `admin` | session revocation tests | 충족 |
| FR-PRODUCT-001 | 상품·이미지 등록, 수정, 삭제, 상태 | 판매자 | 필수 | `product`, `storage` | CoreFlow, Product tests, E2E | 충족 |
| FR-SEARCH-001 | 키워드·카테고리·지역·가격 검색 | 전체 | 필수 | product search repositories | CoreFlow, ProductServiceTest | 충족 |
| FR-FAVORITE-001 | 찜 추가·삭제·목록 | 회원 | 중요 | `favorite` | 현재 전체 build, 세부 체크는 NOT_RUN | 구현 확인 |
| FR-CHAT-001 | 상품별 1:1 및 공개 채팅 | 회원 | 필수 | `chat`, STOMP, Chat pages | STOMP tests, shipping E2E | 충족 |
| FR-TRADE-001 | 요청·수락·거절·취소·상태 이력 | 구매자·판매자 | 필수 | `trade`, `TradeStatusPolicy` | policy, concurrency, E2E | 충족 |
| FR-PAYMENT-001 | Mock·토스 TEST 준비/승인/조회/취소 | 구매자 | 필수 | `payment`, Provider Adapter | payment tests, Stub integration, E2E | 대부분 충족 |
| FR-DELIVERY-001 | 결제 전 배송지, 결제 후 송장·배송 | 당사자 | 필수 | `delivery` | CoreFlow shipping, shipping E2E | 충족 |
| FR-DIRECT-001 | 직거래 장소·시간 제안/수락/숨김 | 당사자 | 중요 | `delivery` direct schedule | direct E2E | 충족 |
| FR-REVIEW-001 | 완료 거래의 상호 후기·평점 | 당사자·전체 | 중요 | `review` | shipping E2E | 충족 |
| FR-REPORT-001 | 신고·첨부·분쟁·운영 처리 | 회원·관리자 | 필수 | `report`, `admin` | report E2E, dispute tests | 충족 |
| FR-NOTIFICATION-001 | 거래·신고 상태 알림과 읽음 처리 | 회원 | 중요 | `notification` | 핵심 흐름 화면/코드, 세부 자동 체크 NOT_RUN | 구현 확인 |
| FR-ADMIN-001 | 운영 현황·사용자·상품·신고·결제·분쟁 | 관리자 | 필수 | `admin`, `audit` | access/report E2E | 충족 |
| FR-RECOMMEND-001 | 규칙 기반 추천·최근 본 상품·가격 범위 | 회원 | 부가 | `recommendation` | 전체 build, 세부 체크 NOT_RUN | 구현 확인 |

토스 TEST 요구사항은 코드와 Stub 테스트까지 충족하였으나 보고서 시점 TEST 키가 없어 실제 외부 결제창 수동 승인은 수행하지 않았다. 따라서 라이브 결제까지 충족한 것으로 평가하지 않는다.

## 2.3 비기능적 요구사항

| ID | 요구사항 | 설계·구현 | 확인 결과 |
| --- | --- | --- | --- |
| NFR-SEC-001 | 인증·인가·입력·비밀정보 보호 | Spring Security, CSRF, 객체 인가, STOMP 인가, upload 검증 | 관련 단위·통합·E2E 통과 |
| NFR-DATA-001 | 데이터 무결성 | Flyway, FK, unique/partial unique, CHECK, 상태 이력 | PostgreSQL Testcontainers 통과 |
| NFR-CON-001 | 동시성 | 비관적 잠금, 활성 거래/결제 고유 제약, Idempotency | 동시 수락·결제 테스트 통과 |
| NFR-PERF-001 | 목록 성능 | pagination, 썸네일 batch query, Redis | N+1 방지 단위 테스트 통과; 부하 테스트 미수행 |
| NFR-USE-001 | 사용성·접근성 | 한국어 UI, 역할별 버튼, 로딩·오류·빈 상태, label 중심 폼 | ProductCard·결제 UI 테스트와 화면 캡처 |
| NFR-AVAIL-001 | 가용성 | health check, Redis 장애 scope별 정책, Provider timeout | Docker healthy와 단위 테스트 |
| NFR-MAINT-001 | 유지보수성 | 기능별 모듈, DTO/Service/Policy/Provider 분리, 문서 | 양쪽 build·lint 통과 |
| NFR-EXT-001 | 확장성 | Payment/Email/Identity Provider, public/private storage | 단일 인스턴스 기준; broker 교체 필요 |
| NFR-PORT-001 | 이식성 | Docker Compose, `.env.example`, Flyway | Windows Docker에서 전체 기동 |
| NFR-OBS-001 | 관측성 | request ID 오류 응답, 감사 로그, Actuator | health·404 request ID 테스트; 중앙 관제 미구축 |

## 2.4 핵심 유스케이스

| 유스케이스 | 사용자·사전 조건 | 정상 흐름과 사후 조건 | 예외·보안 조건 |
| --- | --- | --- | --- |
| UC-01 회원가입·로그인 | 비회원, 미가입 이메일 | 유효 입력→계정 생성→세션 로그인 | 강한 비밀번호, CSRF, 중복 이메일·정지 계정 거부, 세션 ID 변경 |
| UC-02 상품 등록 | 로그인 판매자 | 정보·이미지 입력→검증→판매 상태 생성 | 소유자만 변경, 가격·상태 allowlist, 악성 이미지 거부 |
| UC-03 상품 검색 | 전체 사용자 | 키워드·필터→페이지 결과→상세 | 숨김/삭제 정책 적용, pagination 유지 |
| UC-04 상품별 채팅 | 로그인 구매자·판매자 | 방 생성→양방향 메시지→읽음 | REST와 STOMP 모두 당사자 검사, 익명·제3자 거부 |
| UC-05 구매 요청 | 로그인 구매자, 판매 중 타인 상품 | 거래 방식 선택→REQUESTED | 자기 상품·비판매 상태·중복 요청 거부 |
| UC-06 판매자 수락 | 상품 소유자, REQUESTED | 하나 수락→상품 예약→나머지 거절 | 동시 요청은 잠금과 DB 제약으로 한 건만 성공 |
| UC-07 결제 | 구매자, PAYMENT_PENDING | 배송이면 주소 선등록→Mock 또는 Toss TEST→PAID | 서버 금액·주문번호·구매자 재검증, 멱등 처리 |
| UC-08 택배 거래 | PAID 배송 거래 | 판매자 송장→SHIPPED→구매자 수령→DELIVERED | 결제 전 주소 판매자 비노출, 당사자만 변경 |
| UC-09 직거래 | PAID 직거래 | 장소·시간 제안→상대 수락→만남 대기 | 위치 암호화, 완료 후 위치 숨김 |
| UC-10 구매 확정 | DELIVERED 또는 직거래 대기 | 구매자 확정→PURCHASE_CONFIRMED→COMPLETED | 허용 상태·구매자만 수행, 상품 SOLD 수렴 |
| UC-11 후기 | 완료 거래 당사자 | 각자 후기 1회→평점 반영 | 비당사자·중복 작성 거부 |
| UC-12 신고·관리자 처리 | 회원·관리자 | 신고→큐→사유 포함 승인/기각→알림 | 대상·관계·유형·중복 검사, 관리자 role, 감사 기록 |
| UC-13 분쟁 | 거래 당사자·관리자 | DISPUTED→재개·완료·환불 중 결정 | 이전 상태 이력 복구, Provider 환불 완료 전 종결 금지 |

---

# 3. 시스템 설계

## 3.1 전체 구성

```
사용자 브라우저
  |
  v
Nginx
  |-- React SPA
  |-- Spring Boot REST API
  `-- STOMP WebSocket
        |
        |-- PostgreSQL: 영속 데이터·상태·제약
        |-- Redis: 서버 세션·Rate Limit
        |-- MinIO: 공개 상품 이미지·비공개 신고 첨부
        |-- PaymentProvider
        |     |-- Mock Adapter
        |     `-- Toss TEST Adapter
        |-- EmailService
        |     `-- Mock/SMTP Adapter
        `-- IdentityVerificationProvider
              `-- Mock Adapter
```

Nginx는 단일 진입점과 보안 헤더를 제공하고 API·WebSocket을 백엔드로 전달한다. Spring Boot는 모든 최종 권한·상태·금액 판단을 수행한다. PostgreSQL은 영속 상태와 제약, Redis는 서버 세션과 제한 정책, MinIO는 공개 상품 이미지와 비공개 신고 첨부를 분리해 저장한다.

## 3.2 기술 스택과 선정 이유

| 영역 | 기술 | 선정 이유 | 대안 및 판단 |
| --- | --- | --- | --- |
| 언어·런타임 | Java 21 | 장기 지원, 강한 타입, Spring 생태계 | 다른 JVM 언어보다 과제 가독성 우선 |
| 백엔드 | Spring Boot 3.5.16 | REST, Validation, Security, Data 통합 | 경량 프레임워크보다 보안·테스트 통합 우선 |
| 인증 | Spring Security·Session Redis | 서버 중심 권한 변경과 즉시 세션 폐기 | 장기 JWT보다 제재·탈퇴 반영이 단순 |
| DB | PostgreSQL 16.9·Flyway | 상태/결제 제약, partial unique, 이식 가능한 migration | H2는 실제 제약·잠금 차이가 있어 테스트 DB로 사용하지 않음 |
| 캐시·세션 | Redis 7.4.2 | 분산 세션과 Rate Limit | 단일 JVM 메모리는 재시작·확장 한계 |
| 객체 저장 | MinIO | S3 호환 public/private 정책을 로컬 재현 | 로컬 파일만 사용하면 접근 정책 검증이 제한됨 |
| 프런트 | React 19.2.4·TypeScript·Vite | 컴포넌트 UI, 타입, 빠른 개발 빌드 | 서버 템플릿보다 상호작용이 많은 거래 UI에 적합 |
| 서버 상태 | TanStack Query | API 캐시·무효화·로딩/오류 처리 | 전역 상태에 서버 데이터를 중복 저장하지 않음 |
| 실시간 | WebSocket/STOMP | 구독·목적지 기반 채팅 | 단일 인스턴스 simple broker는 운영 확장 시 교체 필요 |
| 배포 | Docker Compose·Nginx | 동일한 의존 서비스와 진입점 재현 | 운영 오케스트레이션은 범위 밖 |
| 테스트 | JUnit 5·Testcontainers·Vitest·Playwright | 계층별 위험과 실제 사용자 흐름 검증 | 외부 Provider는 로컬 Stub으로 결정성 확보 |

## 3.3 백엔드 책임 분리

백엔드는 `auth`, `user`, `product`, `storage`, `chat`, `trade`, `payment`, `delivery`, `review`, `report`, `notification`, `admin`, `audit`, `common/security` 패키지로 기능 경계를 나누었다. Controller는 HTTP 계약·인증 주체·DTO 검증을 받고, Service는 객체 권한과 거래 규칙·트랜잭션을 적용한다. Policy는 상태 전이 allowlist를 독립적으로 표현하고 Repository는 JPA 조회와 잠금에 집중한다. Provider Adapter는 결제·메일·본인인증의 외부 의존성을 내부 상태 변경과 분리한다.

금전 상태에서는 긴 외부 호출과 DB 트랜잭션을 분리하였다. 준비 단계에서 서버 소유 주문번호·금액과 처리 중 상태를 고정하고, 외부 호출이 끝난 뒤 별도 트랜잭션에서 응답을 재검증하여 확정한다. 이 구조는 Provider timeout 때 DB 잠금을 오래 유지하지 않으면서 안전한 재시도를 가능하게 한다.

## 3.4 프런트엔드 설계

React Router는 공개, 인증 필요, 관리자 라우트를 분리한다. 공통 API 클라이언트는 쿠키 세션과 CSRF 토큰을 사용하고, 변경 요청에는 화면이 기대하는 사용자 ID를 전달하여 같은 쿠키 영역에서 다른 탭이 계정을 바꿨을 때 stale 화면의 변경을 막는다. TanStack Query는 거래·상품·알림 상태의 조회와 변경 후 무효화를 담당한다.

폼은 label과 서버 검증 오류를 연결하고, 결제 페이지는 Provider를 명시한다. Toss TEST 모드에서만 클라이언트 키로 SDK를 로드하며 Secret Key는 브라우저 번들에 전달하지 않는다. 채팅은 REST 이력과 STOMP 실시간 메시지를 결합하고 발신자 ID로 `mine` 스타일을 결정한다. 거래 페이지는 서버가 반환한 역할·상태에 따라 가능한 버튼만 표시하지만, 최종 권한은 항상 서버가 재검증한다.

## 3.5 데이터베이스 설계

핵심 엔터티는 User·UserProfile, Product·ProductImage·Favorite, ChatRoom·ChatMessage, Transaction·TransactionStatusHistory, Payment·PaymentEvent·Refund, Delivery·DirectTradeSchedule, Review, Report·ReportAttachment·Dispute, Notification, AuditLog이다. 모든 연관은 FK로 연결하고 거래·결제·신고의 중복은 서비스 검사와 DB 제약을 함께 사용한다.

Flyway V1은 기본 스키마, V2는 참조 데이터, V3는 보안 세션과 신고 첨부, V4는 무결성 제약, V5는 토스 TEST 결제 식별자를 추가한다. 활성 거래·결제·환불·열린 분쟁에는 unique 또는 partial unique가 적용되며, 상태·통화·주문번호는 CHECK 제약으로 잘못된 직접 저장을 줄인다. 배송 전화·주소와 직거래 장소는 AES-GCM 암호문으로 저장하고 DTO에서 역할과 상태에 따라 복호화·마스킹한다. 전체 관계는 ERD (`docs/erd.md`)에 정리하였다.

## 3.6 거래 상태

```
[거래 요청]
REQUESTED
  |-- 판매자 수락 --> ACCEPTED --> PAYMENT_PENDING --> PAID
  |-- 판매자 거절 --> REJECTED
  `-- 구매자 취소 --> CANCELLED

[택배 거래]
PAID --> PREPARING_SHIPMENT --> SHIPPED --> DELIVERED
     --> PURCHASE_CONFIRMED --> COMPLETED

[직거래]
PAID --> DIRECT_MEETING_PENDING --> PURCHASE_CONFIRMED --> COMPLETED

[취소·환불]
PAID 또는 PREPARING_SHIPMENT
  --> CANCEL_REQUESTED
  --> REFUND_REQUESTED
  --> REFUNDED

[분쟁]
PAID / PREPARING_SHIPMENT / SHIPPED / DELIVERED /
DIRECT_MEETING_PENDING / CANCEL_REQUESTED / REFUND_REQUESTED
  --> DISPUTED
  --> 관리자 결정에 따라 재개·완료·취소·환불
```

판매자는 요청을 수락·거절하고 배송 결제 후 송장을 등록한다. 구매자는 결제, 수령, 구매 확정을 수행한다. 분쟁은 현재 상태를 이력에 보존한 뒤 관리자 결정에 따라 이전 상태로 재개하거나 완료·환불로 종결한다. 임의의 역방향 전이는 `TradeStatusPolicy`에서 거부한다.

## 3.7 동시성과 결제 설계

판매자 수락 시 상품과 관련 요청을 비관적 잠금으로 읽고 하나만 활성화하며 나머지를 자동 거절한다. DB partial unique는 서비스 경합을 마지막 단계에서 다시 방어한다. 결제는 서버 생성 Idempotency Key와 Provider 고유 키, active payment unique를 결합하여 순차·동시 중복 요청이 하나의 결과로 수렴하도록 하였다. Webhook은 전송 ID 또는 Provider 이벤트 ID와 payload를 기록해 중복 처리를 막는다.

Mock은 개발 기본값으로 외부 API 없이 결제 흐름을 전개한다. 토스 TEST는 `test_ck_` 클라이언트 키와 `test_sk_` Secret을 분리하고, 서버 준비→SDK 인증→성공 Callback→서버 승인→금액·주문번호 재검증 순서로 동작한다. 일반 결제 Webhook은 전송 ID로 중복을 막고 `paymentKey` 조회 API 결과를 다시 확인한다. 라이브 키는 TEST 설정에서 거부하며 운영 프로필은 toss-test Provider 자체를 거부한다.

## 3.8 배포 설계

Docker Compose는 PostgreSQL, Redis, MinIO, 초기 bucket 작업, backend, frontend, Nginx를 구성한다. health check는 의존 서비스가 준비된 뒤 다음 계층을 시작하게 하며, 영속 데이터는 volume에 둔다. 개발 프로필은 Mock Provider와 개발 seed를 허용하지만 운영 프로필은 기본 Secret, Mock·toss-test, 개발 seed를 fail-fast로 거부한다. 실제 운영에는 TLS 종료, Secret Manager, 사설 MinIO 정책, 백업과 중앙 로그가 추가되어야 한다.

---

# 4. 시스템 구현

## 4.1 개발 및 실행 환경

| 항목 | 버전·도구 |
| --- | --- |
| 운영체제 | Windows 개발 환경 |
| 호스트 Java | Eclipse Temurin OpenJDK 25.0.1 |
| 프로젝트 Java | Java 21, backend 컨테이너 21.0.11 |
| Gradle | Wrapper 9.2.1 |
| Node.js / npm | 24.18.0 / 11.16.0 |
| Backend | Spring Boot 3.5.16 |
| Frontend | React 19.2.4, Vite 실제 빌드 7.3.6 |
| Database / Cache | PostgreSQL 16.9 / Redis 7.4.2 |
| Object Storage | MinIO RELEASE.2025-04-22 |
| Proxy / Container | Nginx 1.28.0 / Docker 29.5.3, Compose v5.1.4 |

## 4.2 디렉터리 구조

```
backend/                 Spring Boot 애플리케이션과 JUnit/Testcontainers
frontend/                React·TypeScript UI와 Vitest/Playwright
infrastructure/          Nginx 등 인프라 설정
docs/                    요구사항·설계·보안·테스트·최종 보고서
docker-compose.yml       전체 실행 환경
docker-compose.dev.yml   인프라 중심 로컬 개발 환경
.env.example             비밀값 없는 환경 변수 예시
README.md                설정·실행·테스트·제한사항
```

## 4.3 핵심 기능 구현

| 기능 | 구현 흐름과 주요 요소 | 보안·예외 | 검증 |
| --- | --- | --- | --- |
| 인증·세션 | AuthController/Service가 가입·로그인·변경·재설정을 처리하고 Redis 세션을 사용 | BCrypt, CSRF, session fixation 방지, 계정 상태·security version, 즉시 폐기 | CoreFlow, AccountSecurity, Password tests |
| 사용자·프로필·차단 | 본인 프로필 변경, 차단 관계, 탈퇴와 관리자 제재 | 본인/관리자 객체 권한, 탈퇴·제재 세션 폐기 | 통합 세션 테스트 |
| 상품 CRUD | ProductController/Service와 상태 엔터티, 페이지 검색 | 소유자 검사, 가격·상태 검증, 활성 거래 정책 | Product tests, E2E |
| 이미지 | ImageUploadService가 원본 decode와 썸네일 생성, storage Provider 저장 | 확장자·MIME·실제 형식·픽셀, 난수 키, 실패 정리 | ImageUploadServiceTest |
| 검색·찜 | 조건 검색, pagination, 찜 목록 | 동적 값 allowlist/JPA binding, 숨김 상태 적용 | CoreFlow, batch thumbnail tests |
| 1:1 채팅 | 방·이력 REST와 STOMP 실시간 메시지 | 방 당사자와 목적지별 인가, 익명 거부 | STOMP tests, shipping E2E |
| 공개 채팅 | 채널, 잠금, 금지 키워드, Feature Flag | 회원·관리자 정책과 allowlist | 전체 build; 세부 회귀 NOT_RUN |
| 구매 요청·수락 | 요청 생성, 판매자 수락, 경쟁 요청 거절, 상태 이력 | 자기 상품/상태/당사자 검사, 잠금·DB unique | policy·concurrency·E2E |
| 결제 | PaymentProvider, Mock, Toss TEST, prepare/confirm/query/cancel/Webhook | 서버 금액·구매자·주문번호, Idempotency, timeout, 중복 이벤트 | 다수 단위·Stub 통합·E2E |
| 배송 | 결제 전 구매자 주소, 결제 후 판매자 송장, 구매자 수령 | AES-GCM, 결제 전 판매자 주소 비노출, 역할 DTO | CoreFlow shipping, E2E |
| 직거래 | 양측 일정 제안·수락, 구매 확정 | 장소 암호화, 완료 후 숨김 | direct E2E |
| 후기 | 완료 거래 당사자의 상호 후기 | 거래당 사용자 1회, 비당사자 거부 | shipping E2E |
| 신고·분쟁 | 대상 신고, private 첨부, 관리자 조치, 분쟁 재개/완료/환불 | 대상·관계·중복·유형 검사, 사유와 감사, 환불 선행 | report E2E, dispute tests |
| 알림 | 거래·신고 이벤트 저장과 읽음·설정 | 사용자 본인 범위 | 화면·코드 확인; 세부 테스트 NOT_RUN |
| 관리자 | 운영 현황, 사용자·상품·신고·거래·결제·분쟁 관리 | `ROLE_ADMIN`, 조치 사유, 감사 로그 | access/report E2E |
| 감사 로그 | 관리자·중요 상태 변경의 작업자·대상·전후 값 기록 | 일반 사용자의 관리 API 차단 | 초기 구현 확인; 전용 조회 테스트 NOT_RUN |

## 4.4 주요 문제와 해결

| 문제 | 원인 | 해결 방법 | 관련 영역 | 검증 |
| --- | --- | --- | --- | --- |
| 다른 탭 로그인 후 stale 화면이 다른 계정처럼 동작 | 동일 Origin 쿠키 세션은 탭별로 분리되지 않음 | 화면 기대 사용자 ID와 서버 인증 사용자 비교, 불일치 경고·변경 거부, 로그인 전환만 허용 | SessionIdentityInterceptor, auth store | 단위 3건·E2E 1건 |
| 판매자 수락 직후 일시적 권한 오류 | 프런트 캐시 사용자/거래 상태와 서버 세션의 불일치 | 세션 사용자 기준 권한과 Query cache 무효화 정리 | auth/trade frontend | 전체 배송 E2E |
| 결제 후 배송지를 요구하여 판매자 송장 흐름 단절 | 배송지 생성 시점이 상태 흐름과 맞지 않음 | 배송 거래는 수락 후 주소 선입력, 주소 없으면 결제 비활성화 | DeliveryService, PaymentService, 거래 UI | 단위·통합·E2E |
| 채팅 메시지가 모두 한 명의 발신처럼 표시 | 현재 사용자 판별과 메시지 스타일 기준 불일치 | 서버 발신자 ID와 인증 사용자 ID로 `mine` 결정 | Chat page/components | 양측 브라우저 E2E |
| 채팅 composer와 footer 겹침 | 일반 페이지 footer와 고정 채팅 viewport 충돌 | 채팅 라우트에서 footer 제외, composer viewport 내부 배치 | layout/chat CSS | E2E bounding box 확인 |
| 제3자 STOMP 구독 가능성 | HTTP 인가만으로 WebSocket 목적지를 보호할 수 없음 | CONNECT/SUBSCRIBE/SEND interceptor와 당사자 검사 | StompAuthorizationInterceptor | STOMP 단위 테스트 |
| 제재·탈퇴 후 기존 세션 | 인증 시점 principal만 신뢰 | security version·현재 상태 재검증과 Redis 세션 인덱스 폐기 | common/security | 통합·단위 테스트 |
| 신고 첨부 공개 가능성 | 상품 이미지와 같은 공개 저장 정책 | private storage와 인가 다운로드로 분리 | storage/report, V3 | 통합·컨트롤러 테스트 |
| 중복 결제와 긴 DB 잠금 | 외부 호출과 내부 상태 변경이 한 경계에 결합될 위험 | 준비/호출/확정 분리, Idempotency와 unique | PaymentTransactionService, V4/V5 | 동시성·timeout 테스트 |
| 이미지 폭탄·고아 파일 | 메타데이터만 검증하거나 썸네일 실패 정리 누락 | 실제 decode·픽셀 상한·실패 원본 삭제 | ImageUploadService | 보안 파일 테스트 |
| X-Forwarded-For 위조 | 모든 전달 헤더를 신뢰하면 IP 제한 우회 | 설정한 신뢰 프록시에서만 전달 IP 수용 | ClientIpResolver | 단위 2건 |
| 상품 대표 이미지 N+1 | 상품별 이미지 조회 | 페이지 ID를 한 번에 batch 조회 | ProductService | 쿼리·pagination 단위 테스트 |
| 토스 Callback 금액 신뢰 | 브라우저 Callback 값은 변조 가능 | 서버 저장 금액·orderId·구매자 재검증 후 승인 | TossPaymentService | tamper·mismatch 테스트 |

---

# 5. 체크리스트 및 테스팅

## 5.1 목표와 계층

테스트는 기능 요구사항뿐 아니라 권한, 거래 상태, 결제 무결성, 동시성, 보안 회귀, 실제 PostgreSQL·Redis 동작과 사용자 관점의 전체 흐름을 검증하는 것을 목표로 하였다.

| 계층 | 도구 | 주요 목적 |
| --- | --- | --- |
| 단위 | JUnit 5, Mockito | 상태 정책, Provider 응답, 파일·보안 경계 |
| 통합 | Spring Boot Test, Testcontainers | 실제 PostgreSQL·Redis, 인증·세션·배송·결제 |
| 동시성 | JUnit, PostgreSQL | 동시 수락·결제의 단일 결과 수렴 |
| 프런트 | Vitest, Testing Library | 라우트·상태·Toss Callback·접근성 |
| E2E | Playwright | 구매자·판매자·관리자 전체 흐름 |
| 외부 계약 | JDK HTTP Stub | Toss 승인·조회·취소·timeout의 결정적 검증 |
| 스모크 | Docker Compose, HTTP | build/up/health/API/보안 헤더 |

## 5.2 실제 실행 결과

| 구분 | 명령 | 테스트 파일·클래스 | 테스트 수 | 성공 | 실패 | Skipped |
| --- | --- | --- | --- | --- | --- | --- |
| 백엔드 | `./gradlew clean test` | 23 suites | 65 | 65 | 0 | 0 |
| 프런트 | `npm run test -- --run` | 8 files | 14 | 14 | 0 | 0 |
| E2E | `npm run e2e -- --project=chromium` | 5 specs | 5 | 5 | 0 | 0 |

추가로 백엔드 build 3초, 프런트 production build 3.79초, lint 오류·경고 0, npm audit 취약점 0을 확인하였다. Docker Compose는 backend·frontend 이미지를 빌드하고 6개 장기 서비스가 healthy, `minio-init`이 exit 0인 상태로 기동하였다. `/healthz`는 HTTP 200, Actuator는 `UP`, 상품 API는 최초 스모크 시 전체 4개 중 1개를 반환하였다.

초기 Compose 기동은 `toss-test` Provider인데 키가 비어 있어 backend가 fail-fast로 중단되었다. 실제 키를 추가하지 않고 로컬 Provider를 `mock`으로 바꾼 뒤 성공하였다. 이는 안전하지 않은 설정을 거부하는 정상 동작이며, 토스 외부 TEST 승인 성공으로 기록하지 않았다.

## 5.3 핵심 E2E 결과

- 택배: 상품 등록→검색→양방향 채팅→구매 요청→수락→배송지 등록→Mock 결제→송장→수령→구매 확정→상호 후기를 재현하였다.
- 직거래: 상품 등록→요청→수락→Mock 결제→장소·시간 제안→상대 수락→구매 확정→완료 후 위치 숨김을 재현하였다.
- 신고: 상품 신고→관리자 큐→사유 포함 숨김 조치→신고자 결과 조회를 재현하였다.
- 접근 제어: 타인 상품 수정, 비당사자 채팅 조회, 일반 회원 관리자 접근을 거부하였다.
- 세션: 다른 계정으로 변경된 공유 세션에서 stale 화면의 변경 요청을 거부하였다.

Testcontainers를 사용한 이유는 H2가 PostgreSQL의 partial unique, CHECK, 잠금과 경쟁 조건을 동일하게 재현하지 못하기 때문이다. Toss HTTP Stub은 외부 키·네트워크·테스트 상점 상태에 좌우되지 않고 요청 인증과 응답 검증을 반복 가능하게 한다. 단, 실제 SDK 창의 외부 상호작용을 대신하지는 않는다.

세부 체크리스트는 test-checklist.md (`docs/test-checklist.md`), 실행 원문 요약은 execution-summary.md (`docs/report-evidence/execution-summary.md`)에 기록하였다. 이번 최종 실행에서 Pixel 7 프로젝트는 `NOT_RUN`, 실제 토스 TEST 결제창은 키 부재로 `BLOCKED`다.

---

# 6. 보안 약점 분석 및 개선

## 6.1 점검 방법

요구사항 기반 위협 분석, 객체 권한·입력·상태 전이 코드 리뷰, 초기와 후속 Git diff 비교, 보안·통합·동시성 테스트, Docker·운영 설정과 추적 파일 Secret 검사를 수행하였다. 후속 diff로 확인되지 않은 개선은 제외하고 초기부터 존재한 BCrypt·CSRF·CSP·JPA binding·감사 로그와 구분하였다.

## 6.2 핵심 개선 전후

| 항목 | 개선 전 위험 | 개선 후 통제 | 검증 |
| --- | --- | --- | --- |
| STOMP 권한 | 인증만으로 타인 목적지 추측 | 목적지 allowlist와 채팅 당사자 검사 | 제3자 구독·익명 거부 |
| 세션 폐기 | 정지·탈퇴 후 기존 세션 지속 | security version, 현재 상태, Redis 사용자 세션 폐기 | 제재·변경·탈퇴 통합 테스트 |
| 신고 첨부 | 공개 파일 정책과 혼재 | private storage와 인가 다운로드 | 제3자·익명 차단 |
| 결제 | 클라이언트 금액·중복·장기 잠금 | 서버 금액, Idempotency, DB unique, 외부 호출 경계 분리 | tamper·동시성·timeout |
| 이미지 | MIME/확장자 우회·픽셀 폭탄·고아 파일 | 실제 decode·차원·실패 정리 | 위조·SVG·대형 이미지 |
| 배송 개인정보 | 암호화 저장 중에도 결제 전 과다 노출 가능 | 기존 AES-GCM 유지, 상태/역할별 DTO와 마스킹 강화 | 결제 전 비노출·E2E |
| 운영 설정 | Mock·기본 Secret으로 prod 기동 | ProductionSafetyValidator fail-fast | unsafe prod 거부 |
| 토스 TEST | Secret 노출·Callback 값 신뢰·live key 오사용 | 클라이언트/Secret 분리, 서버 승인, TEST prefix 검사 | Stub·mismatch·live key 거부 |

DB V3~V5는 활성 결제·환불·분쟁·주문번호와 상태·통화에 제약을 추가하여 애플리케이션 검사를 우회한 중복 상태도 방어한다. Rate Limit은 신뢰 프록시 CIDR만 전달 IP를 인정하고 보호 기능은 Redis 장애 시 fail-closed로 처리한다.

## 6.3 남은 보안 위험

실운영 TLS, Secret Manager, PostgreSQL·MinIO 자동 백업과 복구 훈련, 중앙 로그·경보, 악성 파일 안티바이러스, 실제 PG·본인인증 계약, 개인정보 보존기간 자동화, 다중 인스턴스 메시지 broker가 남아 있다. 따라서 현재 구현을 운영 보안이 완성되었거나 OWASP 인증을 받은 시스템으로 표현할 수 없다. 13개 상세 개선과 남은 위험은 security-improvement-report.md (`docs/security-improvement-report.md`)에 정리하였다.

---

# 7. 유지보수 계획

## 7.1 버전과 변경 절차

현재 실제 이력은 `main`에 의미 있는 4개 커밋으로 구성되어 있다. 향후 협업에서는 기능 브랜치, Pull Request, 코드 리뷰, 의미 있는 커밋, Tag·Release와 CHANGELOG를 도입하는 것을 계획으로 구분한다.

```
요구사항 확인
→ 영향 분석
→ 설계·상태·DB 변경 검토
→ 구현
→ 단위·통합·동시성 테스트
→ 프런트·E2E
→ 문서와 migration 갱신
→ 배포
→ health·로그·지표 확인
```

## 7.2 장애 대응

| 장애 | 우선 확인 | 대응 원칙 |
| --- | --- | --- |
| PostgreSQL | health, 연결, migration, 잠금 | 쓰기 중단·백업 보호·일관성 확인 후 복구 |
| Redis | 세션·Rate Limit·연결 | 보호 scope fail-closed 영향 확인, 세션 재로그인 안내 |
| MinIO | bucket·권한·용량 | 업로드 제한, public/private 정책 보존, DB/객체 고아 대조 |
| 결제 Provider | timeout·응답·조회 상태 | 무작정 재승인 금지, 불확정 상태 조회·멱등 재시도 |
| Webhook | 지연·중복·전송 ID | Provider 조회 재검증, 중복 이벤트 무시, 누락 대사 |
| WebSocket | 연결·구독 권한·broker | REST 이력 유지, 재연결, 분산 broker 상태 점검 |
| 의심 계정 | 감사·세션·신고 근거 | 자동 영구 제재 금지, 관리자 검토 후 세션 폐기 |
| 무결성 문제 | 상태 이력·DB 제약·감사 로그 | 임의 DB 수정 전 원인·영향·복구 SQL 검토 |

## 7.3 백업과 보안 유지보수

PostgreSQL과 MinIO 객체는 같은 복구 시점으로 백업하고 암호화 키를 별도 안전 저장해야 한다. Flyway 파일은 애플리케이션 버전과 함께 보존한다. Redis는 영속 원장의 대체가 아니므로 세션·제한 상태 손실을 전제로 복구 절차를 준비한다. 현재 자동 백업과 복구 훈련은 구현된 기능이 아니라 운영 권장안이다.

의존성 업데이트, Secret 회전, 관리자 계정 최소화, 감사·결제 로그 정기 검토, 취약점 대응, 계정 제재와 개인정보 삭제 회귀 테스트를 수행한다. 라이브 PG Adapter를 추가할 때는 공식 API, Webhook, 정산 대사, 취소·환불과 장애 시나리오를 별도로 검증해야 한다.

## 7.4 기술 부채 우선순위

| 우선순위 | 개선 항목 | 이유 |
| --- | --- | --- |
| 높음 | TLS·Secret Manager | 인증·개인정보·결제 Secret 보호 |
| 높음 | 백업·복구 검증 | 거래·증거 데이터 보호 |
| 높음 | 실제 PG 계약 시 Adapter 검증 | 금전 상태와 정산 위험 |
| 중간 | 외부 STOMP broker/Redis fan-out | 수평 확장과 메시지 일관성 |
| 중간 | 직거래 변경·취소·만료 | 상태 생명주기 완성도 |
| 중간 | 전문 검색/PostGIS | 데이터 증가와 거리 정확도 |
| 낮음 | 지도·택배사 API | 사용자 편의 개선 |

---

# 8. 과제 요구사항 충족 결과

| 판정 | 수 | 설명 |
| --- | --- | --- |
| 충족 | 11 | 플랫폼, 분석·설계·구현, 체크리스트, 보안, GitHub·README, AI 활용 |
| 대부분 충족 | 3 | 테스트·유지보수·보안 최소화의 운영/외부 검증이 남음 |
| 검증 불가 | 1 | 공식 다음 페이지 최소 요구사항 원문 미제공 |
| 부분 충족·미충족 | 0 | 현재 확인 범위에서 확정 항목 없음 |

공식 과제 안내의 “다음 페이지 최소 요구사항” 원문은
현재 저장소 및 제공 자료에서 확인되지 않았다.

따라서 본 보고서는 현재 저장소의 요구사항 문서와
구현된 중고거래 플랫폼의 핵심 사용자 흐름을 기준으로 작성하였다.
공식 최소 요구사항 원문을 확보하면 부록의 요구사항 추적표에
해당 항목을 추가하여 최종 대조해야 한다.

전체 ASG-01~15 판정은 assignment-compliance.md (`docs/assignment-compliance.md`)에 제시하였다. 기능이 많다는 사실로 확인할 수 없는 공식 요구사항까지 충족했다고 주장하지 않았다.

---

# 9. 프로젝트 결과 및 한계

## 9.1 결과와 강점

본 프로젝트는 상품 CRUD에 머물지 않고 구매자·판매자·관리자의 전체 거래 흐름을 연결하였다. 상태 정책과 이력, 객체 인가, 동시 수락·결제 제약, 배송 개인정보 암호화, 신고 첨부 비공개, Redis 세션 즉시 폐기와 STOMP 권한을 코드와 테스트에 함께 반영하였다. Mock Provider로 외부 자격증명 없이 핵심 흐름을 재현하고, Toss TEST Adapter는 실제 결제와 분리된 서버 승인 구조를 갖추었다.

Docker Compose를 통한 재현성과 Flyway migration, 실제 PostgreSQL·Redis Testcontainers, 프런트 단위와 브라우저 E2E를 갖추었다. GitHub 저장소는 public이며 README에 Docker·로컬 실행, TEST 키 관리, 테스트와 제한사항이 정리되어 있다.

## 9.2 한계

- 실제 토스 TEST 결제창은 보고서 시점 키 부재로 수동 실행하지 않았다. Stub 테스트를 실제 외부 승인으로 간주하지 않는다.
- 라이브 결제, 부분 환불, 정산, 에스크로와 실제 본인인증은 지원하지 않는다.
- 거리 검색은 PostGIS가 아닌 bounding-box 근사다.
- Spring simple broker는 단일 인스턴스용이며 수평 확장 전 외부 broker가 필요하다.
- TLS, Secret Manager, 사설 MinIO 운영 정책, 자동 백업·복구와 중앙 로그·경보가 없다.
- 악성 이미지 안티바이러스, 개인정보 보존기간 자동화가 없다.
- Pixel 7 Playwright 프로젝트, 일부 세부 부정 시나리오와 부하·침투 테스트는 이번 최종 실행에서 수행하지 않았다.
- 공식 “다음 페이지 최소 요구사항” 원문이 없어 해당 항목은 검증 불가다.

---

# 10. 결론

다시마켓은 중고 상품 등록부터 채팅, 구매 요청, 결제, 배송·직거래, 구매 확정, 후기, 신고·분쟁과 관리자 처리까지 핵심 흐름을 구현하였다. 기능별 권한을 서버 객체 관계로 검사하고 거래·결제 상태를 allowlist와 DB 제약으로 관리함으로써 단순 화면 구현보다 무결성과 보안 경계를 우선하였다.

최종 검증에서 백엔드 65개, 프런트 14개, Chromium E2E 5개가 모두 통과했고 Docker 전체 스택과 health/API도 정상 동작하였다. 보안이 완벽하다고 단정할 수는 없으나 초기 구현 이후 실제 diff로 확인되는 13개 보안 개선과 회귀 테스트를 통해 주요 위험을 줄였다. 향후 실제 서비스로 발전시키려면 TLS·Secret·백업·관제·분산 메시징과 계약된 PG/본인인증을 우선 보완해야 한다.

---

# 11. 참고자료

## 11.1 프로젝트 내부 자료

- README (`README.md`)
- 요구사항 (`docs/requirements.md`)
- 아키텍처 (`docs/architecture.md`)
- ERD (`docs/erd.md`)
- API (`docs/api.md`)
- 거래 상태 (`docs/transaction-state.md`)
- 보안 (`docs/security.md`)
- 테스트 (`docs/testing.md`)
- 운영 (`docs/operations.md`)
- 토스 TEST 결제 구현 보고서 (`docs/toss-test-payment-report.md`)

## 11.2 공식 외부 자료

- Spring Boot Reference Documentation
- Spring Security Reference
- PostgreSQL Documentation
- Testcontainers for Java
- React Documentation
- Playwright Documentation
- 토스페이먼츠 결제위젯/SDK v2 문서
- 토스페이먼츠 API Reference
- 토스페이먼츠 API 인증
- 토스페이먼츠 Webhook

---

# 12. 부록

## 부록 A. 요구사항 추적표

- 기능·비기능 요구사항: 본문 2장
- 과제 ASG-01~15: assignment-compliance.md (`docs/assignment-compliance.md`)
- 공식 최소 요구사항: 원문 미확보로 `검증 불가`; 확보 후 `MIN-001`부터 추가

## 부록 B. 테스트 체크리스트

- 기능·보안 테스트 체크리스트 (`docs/test-checklist.md`)
- 실행 및 검증 결과 (`docs/report-evidence/execution-summary.md`)
- 화면 및 사용자 흐름 결과 (`docs/report-evidence/manual-test-results.md`)

## 부록 C. 보안 개선 상세표

- SEC-001~SEC-013 보안 개선 보고서 (`docs/security-improvement-report.md`)

## 부록 D. 주요 API

| 경로 | 주요 책임 | 접근 범위 |
| --- | --- | --- |
| `/api/auth/**` | 가입·로그인·로그아웃·세션·재설정 | 일부 공개 |
| `/api/users/**` | 프로필·차단·비밀번호·탈퇴 | 공개 조회/본인 변경 |
| `/api/products/**` | 상품 CRUD·검색·이미지 | 공개 조회/소유자 변경 |
| `/api/chat/**`, `/api/public-chat/**` | 1:1·공개 채팅 | 참여자/회원 |
| `/api/transactions/**` | 구매 요청·상태 전이 | 거래 당사자 |
| `/api/payments/**` | Mock/Toss TEST·조회·환불·Webhook | 구매자/당사자/Provider |
| `/api/deliveries/**` | 주소·송장·직거래 | 거래 당사자 |
| `/api/reviews/**` | 후기·평점 | 공개 조회/완료 거래 당사자 |
| `/api/reports/**`, `/api/disputes/**` | 신고·첨부·분쟁 | 회원/당사자/관리자 |
| `/api/notifications/**` | 알림·설정 | 본인 |
| `/api/admin/**` | 운영·제재·조치 | 관리자 |

세부 계약과 오류 형식은 api.md (`docs/api.md`)를 따른다.

## 부록 E. 실행 및 환경설정

가장 간단한 Mock 실행은 다음과 같다.

```powershell
Copy-Item .env.example .env
docker compose up -d --build
docker compose ps
```

브라우저에서 `http://localhost`에 접속한다. `.env.example`의 개발 기본값을 그대로 복사했을 때 Provider는 Mock이어야 하며 실제 금액이 결제되지 않는다. 토스 TEST를 사용하려면 루트 `.env`에 같은 테스트 상점의 `TOSS_CLIENT_KEY=test_ck_...`, `TOSS_SECRET_KEY=test_sk_...`, `APP_PAYMENT_PROVIDER=toss-test`를 설정하고 이미지를 다시 빌드한다. Docker 없이 프런트를 실행하면 `frontend/.env.local`의 `VITE_TOSS_CLIENT_KEY`가 필요하다. Secret과 `.env`는 커밋하지 않는다.

```powershell
cd backend
.\gradlew.bat clean test
.\gradlew.bat build

cd ..\frontend
npm ci
npm run lint
npm run test -- --run
npm run build
npm run e2e -- --project=chromium
```
