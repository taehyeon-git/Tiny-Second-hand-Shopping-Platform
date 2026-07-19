# 보안 약점 분석 및 개선 보고서

## 1. 점검 범위와 방법

점검은 요구사항 기반 위협 분석, 현재 코드 리뷰, 객체 권한과 입력 검증 확인, 거래 상태 전이 검토, 주요 커밋의 실제 diff 비교, 자동 보안·통합·동시성 테스트, Docker 운영 설정 검토로 수행했다. OWASP Top 10 분류를 참고했지만 OWASP 준수 인증이나 전문 침투 테스트를 수행했다는 의미는 아니다.

분석 기준은 `e378439` 초기 구현과 후속 `8bd2368`, `e15272e`, `6675819`의 변화다. diff에서 확인되지 않은 개선은 결과에 포함하지 않았다.

## 2. 보안 개선 상세표

| ID | 분류 | 기존 약점 | 위험 | 수정 내용 | 관련 파일 | 테스트 | 남은 위험 |
|---|---|---|---|---|---|---|---|
| SEC-001 | 접근 통제 | 인증 사용자라도 타인의 private STOMP 목적지를 추측할 여지 | 대화 도청·사칭 | CONNECT 인증, SUBSCRIBE·SEND 목적지 allowlist와 채팅 당사자 검사 | `chat/config/StompAuthorizationInterceptor.java` | 제3자 구독·익명 연결·정상 구독·비정상 목적지 | 다중 인스턴스에서는 외부 Broker 권한 모델 재검증 필요 |
| SEC-002 | 민감 파일 | 신고 증거가 공개 상품 이미지 경로 정책과 섞일 수 있음 | 개인정보·증거 공개 | public/private 저장 Provider 분리, 신고자·관리자 인가 다운로드, public cache 금지 | `storage/*PrivateStorageProvider.java`, `report/controller/ReportController.java`, V3 | 익명·제3자 거부, 신고자·관리자 허용, legacy public route 차단 | 악성코드 검사·DLP 미연동 |
| SEC-003 | 세션 | 정지·탈퇴·비밀번호 변경 후 기존 세션이 남을 가능성 | 제재 우회·계정 탈취 지속 | 사용자별 Redis 세션 인덱스, security version, 매 요청 계정 상태 검사, 즉시 폐기 | `common/security/UserSessionService.java`, `AccountSecurityService.java` | 정지·stale session·변경·탈퇴·재설정 세션 거부 | Redis 운영 장애·복구 절차 필요 |
| SEC-004 | 안전한 설정 | 운영에서 Mock, 기본 관리자/암호화 Secret, 개발 seed 사용 가능 | 가짜 결제·키 추측·테스트 계정 노출 | prod profile fail-fast validator와 운영 설정 분리 | `common/config/ProductionSafetyValidator.java`, `application-prod.yml` | 안전하지 않은 설정·toss-test 운영 기동 거부 | Secret Manager와 배포 정책 미연동 |
| SEC-005 | 계정 복구 | 복수 활성 재설정 토큰, URL·로그 노출, 기존 세션 유지 가능성 | 계정 탈취·토큰 재사용 | 토큰 SHA-256 저장, 이전 토큰 폐기, URL fragment, Rate Limit, 성공 시 세션 폐기, DB 제약 | `auth/service/AuthService.java`, `SmtpEmailService.java`, V4 | 이전·재사용 토큰 및 기존 세션 거부 | 실제 SMTP 전달성·만료 경계 수동 검증 필요 |
| SEC-006 | 결제 무결성 | 클라이언트 금액 신뢰와 중복·동시 승인 가능성 | 과소 결제·중복 처리 | 서버 소유 금액·주문번호, 구매자 확인, Idempotency, active payment unique, 응답 재검증 | `payment/service/PaymentService.java`, `TossPaymentService.java`, V4·V5 | 금액 조작·순차 재시도·동시 결제·Webhook 중복 | 운영 PG 계약·정산 대사 미지원 |
| SEC-007 | 트랜잭션 | 외부 Provider 호출 동안 DB 잠금을 유지할 수 있음 | 잠금 장기화·데드락·불확정 상태 | 준비 트랜잭션, 외부 호출, 결과 확정 트랜잭션을 분리하고 불확정 상태 보존 | `payment/service/PaymentTransactionService.java`, `TossPaymentService.java` | decline·timeout·응답 불일치·safe retry | 실제 네트워크 장애·장기 지연 chaos test 필요 |
| SEC-008 | 파일 업로드 | 확장자/MIME만 믿거나 큰 픽셀·고아 파일이 남을 수 있음 | 스크립트·리소스 고갈·저장소 오염 | 확장자·선언 MIME·실제 decode 교차 검사, 픽셀 상한, 난수 키, 썸네일 실패 정리 | `storage/ImageUploadService.java` | PNG, MIME 위조, 이중 확장자, SVG, 과대 차원, 실패 정리 | 안티바이러스·콘텐츠 샌드박스 미연동 |
| SEC-009 | 개인정보 | 암호화 저장은 적용되어 있었으나 결제 전 판매자에게 전체 배송지가 노출될 가능성 | 주소·전화번호 과다 노출 | 기존 AES-GCM 저장을 유지하고 배송지 선입력 흐름, 역할·상태별 DTO, 결제 전 판매자 비노출과 전화번호 마스킹을 추가 | `common/security/FieldEncryptionService.java`, `delivery/service/DeliveryService.java` | 수정 가능 시점과 결제 전 판매자 비노출, E2E 배송 흐름 | 키 회전·보존기간 자동화 미구현 |
| SEC-010 | 신고 악용 | 존재하지 않는 대상·관계없는 메시지·중복 신고 가능성 | 관리자 업무 방해·허위 제재 | 대상 실재, 메시지 관계, 유형 allowlist, 중복 제약 및 조치 사유 | `report/service/ReportService.java`, V4 | 정상 신고·관리자 조치 E2E, 제약 적용 | 허위 대상·중복·관계없는 메시지 직접 회귀 테스트 미실행 |
| SEC-011 | 네트워크·가용성 | 임의 XFF 신뢰와 Redis 장애 시 일률적 우회 가능성 | Rate Limit 우회·DoS | 신뢰 프록시 CIDR에서만 전달 IP 수용, 보호 scope fail-closed·일반 scope fail-open | `ClientIpResolver.java`, `RateLimitService.java` | 위조 XFF·신뢰 프록시·Redis 장애 2정책 | 운영 프록시 CIDR 오설정 가능성 |
| SEC-012 | DB 무결성 | 서비스 계층 검사만으로 중복 거래·결제·환불 방어 | 경쟁 조건·중복 금전 상태 | unique, partial unique, CHECK, 상태·통화·주문번호 제약 추가 | `V3__...sql`, `V4__integrity_constraints.sql`, `V5__toss_test_payments.sql` | PostgreSQL Testcontainers 마이그레이션·동시성 성공 | 수동 DB 변경 권한 통제와 정기 무결성 점검 필요 |
| SEC-013 | 토스 TEST | Secret의 프런트 노출, Callback 값 신뢰, 라이브 키 오사용 가능성 | 키 유출·금액 변조·실결제 위험 | 클라이언트/Secret 분리, 서버 승인, TEST prefix 검사, live key·prod provider 거부, Webhook 조회 재검증 | `TossTestPaymentProvider.java`, `PaymentProviderConfigurationValidator.java`, frontend Toss pages | Basic Auth·order/amount mismatch·live key 거부·Webhook 중복 | 실제 TEST 키 수동 창·공개 Webhook 수신 미검증, 라이브 Adapter 미지원 |

## 3. 처음부터 적용된 보안 통제

다음 항목은 후속 개선을 새로 적용한 것으로 포장하지 않고 초기 `e378439` 구현부터 존재한 통제로 분류한다.

- BCrypt 기반 비밀번호 해시와 비밀번호 원문 비저장
- Spring Security 서버 세션과 로그인 시 세션 ID 변경
- 쿠키 기반 CSRF 토큰과 변경 요청 검증
- 허용 Origin 기반 CORS
- React 기본 escaping과 서버 DTO validation
- Spring Data JPA parameter binding
- CSP, `X-Content-Type-Options`, `X-Frame-Options`, Referrer·Permissions Policy
- 거래 상태 allowlist와 관리자 행위 감사 로그
- 역할 기반 관리자 라우트와 객체 소유자 검사
- 배송지·직거래 위치의 AES-GCM 필드 암호화

후속 개선은 이 기본 통제 위에 WebSocket 목적지, stale 세션, 비공개 첨부, 결제/DB 동시성 등 더 세밀한 경계를 추가했다.

## 4. 위협별 효과

| 위협 | 주요 통제 | 검증 수준 |
|---|---|---|
| 타인 객체 접근 | 서비스 객체 인가, STOMP 당사자 검사, 관리자 role | REST/E2E·단위 테스트 |
| 계정 상태 우회 | security version, Redis 세션 인덱스, 매 요청 검사 | 통합·단위 테스트 |
| 결제 금액·중복 조작 | 서버 금액, 주문번호, 멱등성, DB unique | 단위·통합·동시성 테스트 |
| 파일 위장·노출 | decode 검증, private bucket, 인가 다운로드 | 단위·통합 테스트 |
| 개인정보 과다 노출 | AES-GCM, 상태/역할 DTO, 마스킹 | 통합·E2E 테스트 |
| 안전하지 않은 운영 기동 | prod fail-fast, TEST/live 키 검사 | 단위 및 실제 빈 키 기동 거부 관찰 |

## 5. 남아 있는 위험

| 우선순위 | 남은 위험 | 필요한 조치 |
|---|---|---|
| 높음 | 실운영 TLS 미적용 | 인증서 자동 갱신, HTTPS 강제, HSTS 운영 검증 |
| 높음 | Secret Manager 미연동 | DB·세션·암호화·PG Secret을 외부 비밀 저장소로 이동·회전 |
| 높음 | 자동 백업·복구 훈련 미수행 | PostgreSQL·MinIO 암호화 백업과 정기 복구 리허설 |
| 높음 | 실제 PG·본인인증 계약 미지원 | 계약 후 별도 Adapter, 공식 보안·정산 검증 |
| 중간 | 중앙 로그·경보 미구축 | 비식별 중앙 수집, 결제·권한·관리자 이상 알림 |
| 중간 | 악성 파일 탐지 미연동 | AV/CDR 또는 격리 스캔 파이프라인 |
| 중간 | simple STOMP broker | 외부 STOMP broker 또는 Redis fan-out과 분산 권한 검증 |
| 중간 | 개인정보 수명주기 자동화 한계 | 보존기간, 삭제·파기 증적, 키 회전 정책 |
| 중간 | 직거래 일정 변경·취소·자동 만료 미지원 | 명시적 상태·만료 작업과 경쟁 조건 테스트 |
| 낮음 | bounding-box 거리 근사 | PostGIS 도입 시 정확도·인덱스·정보 최소화 재검토 |

## 6. 결론

현재 구현은 과제용 단일 인스턴스 Mock/TEST 환경에서 핵심 객체 권한, 세션, 거래 상태와 결제 무결성 위험을 구체적으로 줄였다. 다만 애플리케이션 코드의 방어가 운영 보안 전체를 대신하지는 않는다. TLS, 비밀 관리, 백업, 관제, 계약된 PG와 본인인증, 분산 메시징을 갖추기 전에는 실제 서비스 운영 준비가 끝났다고 판단할 수 없다.
