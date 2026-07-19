# 기능·보안 테스트 체크리스트

## 1. 판정과 실행 기준

| 상태 | 의미 |
|---|---|
| PASS | 보고서 작성 시점의 자동 또는 명시적 스모크 검증 통과 |
| FAIL | 검증을 실행했으며 기대 결과와 다름 |
| BLOCKED | 외부 키·계약·환경이 없어 실행 불가 |
| NOT_RUN | 구현 또는 코드 검토 여부와 무관하게 해당 세부 시나리오를 이번 실행에서 직접 검증하지 않음 |

검증 기준은 `main` 커밋 `667581950ae4bc41a0b32e6aed9e313da5c0646d`, 2026-07-19 (KST)이다. 상세 수치는 [실행 요약](report-evidence/execution-summary.md)을 따른다.

## 2. 인증

| ID | 요구사항 | 사전 조건 | 테스트 절차 | 예상 결과 | 실제 결과 | 상태 | 증거 |
|---|---|---|---|---|---|---|---|
| AUTH-001 | 회원가입 | 미가입 이메일 | 유효 사용자 등록 후 로그인 | 계정 생성·인증 성공 | PostgreSQL 통합 흐름 성공 | PASS | `CoreFlowIntegrationTest.signupLoginProductCreateSearchAndAccessControl` |
| AUTH-002 | 중복 가입 | 기존 이메일 | 같은 이메일 재등록 | 409 등 중복 거부 | 별도 세부 실행 없음 | NOT_RUN | 구현 코드 검토만 수행 |
| AUTH-003 | 로그인 | 활성 계정 | 올바른 자격증명 제출 | 세션 생성 | 통합·E2E 로그인 성공 | PASS | CoreFlow, Playwright helpers |
| AUTH-004 | 실패 로그인 | 활성 계정 | 잘못된 비밀번호 제출 | 인증 거부·정보 비노출 | 별도 세부 실행 없음 | NOT_RUN | 보안 설정 코드 검토 |
| AUTH-005 | 로그아웃 | 로그인 세션 | 로그아웃 요청 후 보호 API 호출 | 세션 무효화·401 | 별도 세부 실행 없음 | NOT_RUN | AuthController 구현 확인 |
| AUTH-006 | 비밀번호 변경 | 다중 세션 | 비밀번호 변경 후 기존 세션 사용 | 다른 세션 폐기 | 통합 테스트 성공 | PASS | `passwordChangeAndWithdrawalRevokeOtherSessions` |
| AUTH-007 | 비밀번호 재설정 | 활성 계정·Mock 메일 | 요청 후 새 비밀번호 확정 | 해시 토큰으로 재설정 | 통합 테스트 성공 | PASS | `newPasswordResetTokenInvalidatesPreviousTokenAndExistingSession` |
| AUTH-008 | 이전·재사용 토큰 | 여러 번 발급하거나 이미 사용한 토큰 | 이전·사용 토큰 재제출 | 거부 | 이전 토큰 무효화·재사용 거부 성공 | PASS | CoreFlow reset token 테스트 |
| AUTH-009 | 만료 토큰 | 만료 시각이 지난 토큰 | 재설정 확정 | 거부 | 만료 경계 전용 실행 없음 | NOT_RUN | 만료 검사 코드 확인 |
| AUTH-010 | 세션 폐기 | 비밀번호 변경·탈퇴·제재 | 기존 세션으로 API 접근 | 즉시 거부 | 통합·단위 테스트 성공 | PASS | CoreFlow, `AccountSecurityServiceTest` |
| AUTH-011 | 정지·탈퇴 계정 | 정지/탈퇴 사용자 | 기존·신규 로그인 시도 | 접근 거부 | 정지·탈퇴와 세션 폐기 성공 | PASS | CoreFlow, `rejectsSuspendedAccount...` |
| AUTH-012 | 탭 사용자 불일치 | 같은 브라우저 세션의 stale 화면 | 다른 계정 화면에서 변경 요청 | 경고·변경 거부 | 단위·E2E 성공 | PASS | SessionIdentity tests, E2E session identity |

## 3. 상품

| ID | 요구사항 | 사전 조건 | 테스트 절차 | 예상 결과 | 실제 결과 | 상태 | 증거 |
|---|---|---|---|---|---|---|---|
| PROD-001 | 정상 등록 | 로그인 판매자 | 정상 값으로 상품 등록 | 상세 화면 생성 | 통합·배송/직거래 E2E 성공 | PASS | CoreFlow, E2E 2종 |
| PROD-002 | 필수값 누락 | 로그인 판매자 | 제목 등 필수값 제거 | 400·화면 오류 | 별도 세부 실행 없음 | NOT_RUN | DTO validation 확인 |
| PROD-003 | 음수 가격 | 로그인 판매자 | 음수 가격 저장 | 거부 | 엔티티 테스트 성공 | PASS | `ProductTest.validatesPriceAndSaleStatusTransitions` |
| PROD-004 | 검색 | 등록 상품 | 고유 제목 검색 | 대상 상품 반환 | 통합·E2E 성공 | PASS | CoreFlow, shipping/direct E2E |
| PROD-005 | 수정 | 상품 소유자 | 정상 수정 | 변경 반영 | 소유자 정상 수정 세부 미실행 | NOT_RUN | ProductService 구현 확인 |
| PROD-006 | 삭제 | 상품 소유자 | 판매 전 삭제 | 삭제/상태 반영 | 별도 세부 실행 없음 | NOT_RUN | ProductController·Service 검토 |
| PROD-007 | 타인 수정 | 다른 사용자 | PUT 요청 | 403 | E2E에서 403 확인 | PASS | `access-control.spec.ts` |
| PROD-008 | 활성 거래 상품 수정 | 진행 중 거래 | 수정·삭제 요청 | 상태 규칙에 따라 거부 | 별도 세부 실행 없음 | NOT_RUN | 상태 정책 코드 검토 |
| PROD-009 | 목록 성능 | 다수 상품·이미지 | 페이지 검색 | 페이지 유지·썸네일 배치 조회 | 단위 테스트 성공 | PASS | `ProductServiceTest` 2건 |

## 4. 파일

| ID | 요구사항 | 사전 조건 | 테스트 절차 | 예상 결과 | 실제 결과 | 상태 | 증거 |
|---|---|---|---|---|---|---|---|
| FILE-001 | JPEG | 정상 JPEG | 업로드 | 저장·썸네일 | JPEG 전용 실행 없음 | NOT_RUN | 지원 형식 코드 확인 |
| FILE-002 | PNG | 정상 PNG | 업로드 | 난수 키 저장·썸네일 | 성공 | PASS | `storesValidatedPngAndThumbnailWithGeneratedKeys` |
| FILE-003 | 잘못된 확장자 | 비이미지 파일 | 업로드 | 거부 | 결합 보안 테스트 성공 | PASS | `rejectsDoubleExtensionMimeSpoofSvgAndOversizedDimensions` |
| FILE-004 | MIME 위조 | 내용과 MIME 불일치 | 업로드 | 거부 | 성공 | PASS | 같은 ImageUploadServiceTest |
| FILE-005 | 이중 확장자 | `image.png.exe` 형태 | 업로드 | 거부 | 성공 | PASS | 같은 ImageUploadServiceTest |
| FILE-006 | SVG | SVG 파일 | 업로드 | 거부 | 성공 | PASS | 같은 ImageUploadServiceTest |
| FILE-007 | 이미지 폭탄 | 허용 픽셀 초과 | 업로드 | 차원 검사 거부 | 성공 | PASS | 같은 ImageUploadServiceTest |
| FILE-008 | 실패 파일 정리 | 원본 저장 후 썸네일 실패 | 업로드 | 원본 삭제 | 성공 | PASS | `removesOriginalWhenThumbnailStorageFails` |
| FILE-009 | 신고 첨부 권한 | 신고자·관리자·제3자 | 다운로드 경로 호출 | 당사자/관리자만 허용, public cache 금지 | 성공 | PASS | CoreFlow attachment, StorageControllerTest |

## 5. 채팅

| ID | 요구사항 | 사전 조건 | 테스트 절차 | 예상 결과 | 실제 결과 | 상태 | 증거 |
|---|---|---|---|---|---|---|---|
| CHAT-001 | 정상 채팅 | 구매자·판매자 방 | 양쪽 메시지 송수신 | 상대/본인 스타일 구분 | 양방향 E2E 성공 | PASS | shipping E2E |
| CHAT-002 | 제3자 REST 접근 | 타인 채팅방 | 메시지 API 조회 | 403 | 관리자도 비당사자 방 403 | PASS | access-control E2E |
| CHAT-003 | 제3자 STOMP SUBSCRIBE | 타인 방 | private topic 구독 | 연결 거부 | 성공 | PASS | `rejectsThirdPartyPrivateSubscription...` |
| CHAT-004 | 제3자 STOMP SEND | 타인 방 | send destination 발행 | 거부 | 목적지 allowlist는 검증, 제3자 당사자 조합 별도 미실행 | NOT_RUN | StompAuthorizationInterceptorTest |
| CHAT-005 | 차단 | 차단 관계 | 채팅 송수신 | 거부 | 별도 실행 없음 | NOT_RUN | 차단 서비스 코드 검토 |
| CHAT-006 | 공개 채팅 Feature Flag | Flag off/on | 공개 채널 접근 | 설정에 따라 차단/허용 | 별도 실행 없음 | NOT_RUN | 설정 코드 검토 |
| CHAT-007 | 채널 잠금 | 관리자 잠금 채널 | 메시지 발행 | 거부 | 별도 실행 없음 | NOT_RUN | 공개 채팅 관리 코드 검토 |
| CHAT-008 | 금지 키워드 | 키워드 등록 | 포함 메시지 발행 | 정책에 따라 거부 | 별도 실행 없음 | NOT_RUN | 금지 키워드 기능 코드 검토 |
| CHAT-009 | 익명 WebSocket | 비로그인 | STOMP CONNECT | 거부 | 성공 | PASS | `rejectsAnonymousConnect` |

## 6. 거래

| ID | 요구사항 | 사전 조건 | 테스트 절차 | 예상 결과 | 실제 결과 | 상태 | 증거 |
|---|---|---|---|---|---|---|---|
| TRADE-001 | 구매 요청 | 판매 중 상품 | 구매 요청 | REQUESTED | 배송·직거래 E2E 성공 | PASS | E2E 2종 |
| TRADE-002 | 자기 상품 구매 | 본인 상품 | 구매 요청 | 거부 | 별도 실행 없음 | NOT_RUN | TradeService 권한 코드 확인 |
| TRADE-003 | 판매자 수락 | REQUESTED | 판매자 수락 | PAYMENT_PENDING 경로 진입 | E2E 성공 | PASS | E2E 2종 |
| TRADE-004 | 동시 수락 | 복수 요청 | 동시에 수락 | 1건만 성공 | Testcontainers 성공 | PASS | `ConcurrencyIntegrationTest` |
| TRADE-005 | 자동 거절 | 한 요청 수락 | 경쟁 요청 조회 | 나머지 거절 | 동시성 테스트에서 상태 확인 | PASS | `ConcurrencyIntegrationTest` |
| TRADE-006 | 거래 상태 | 임의 상태 | 허용/비허용 전이 | allowlist만 성공 | 정책 테스트 성공 | PASS | `TradeStatusPolicyTest` |
| TRADE-007 | 구매 확정 | 배송/직거래 완료 조건 | 구매자 확정 | COMPLETED·상품 SOLD | E2E·분쟁 서비스 성공 | PASS | E2E 2종, Dispute tests |
| TRADE-008 | 후기 | 완료 거래 | 양측 후기 | 각각 1회 저장 | 배송 E2E 상호 후기 성공 | PASS | shipping E2E |

## 7. 결제

| ID | 요구사항 | 사전 조건 | 테스트 절차 | 예상 결과 | 실제 결과 | 상태 | 증거 |
|---|---|---|---|---|---|---|---|
| PAY-001 | Mock 결제 | 결제 대기 거래 | Mock 안전 결제 | PAID | 배송·직거래 E2E 성공 | PASS | E2E 2종 |
| PAY-002 | 서버 금액 검증 | 상품·거래 | 서버 결제 준비 | 서버 금액 사용 | 성공 | PASS | TossPaymentService, frontend payment tests |
| PAY-003 | 조작 금액 | 변조 Callback | 승인 요청 | Provider 호출 전 거부 | 성공 | PASS | `rejectsTamperedAmountBeforeCallingProvider` |
| PAY-004 | 구매자 검증 | 제3자 사용자 | 타인 거래 결제 | 403 | 해당 조합 별도 실행 없음 | NOT_RUN | PaymentService 권한 코드 검토 |
| PAY-005 | Idempotency | 동일 승인 재요청 | 순차 중복 승인 | 저장 결과 재사용 | 성공 | PASS | TossPaymentService, provider header test |
| PAY-006 | 동시 결제 | 같은 거래 병렬 요청 | 결제 실행 | 1건만 유효 | 성공 | PASS | `ConcurrencyIntegrationTest` |
| PAY-007 | Mock Webhook | 서명·이벤트 | 정상/중복/변조 전송 | HMAC 확인·1회 처리·변조 거부 | 3종 성공 | PASS | `PaymentWebhookServiceTest` |
| PAY-008 | 토스 HTTP Stub 승인 | Stub Provider | TEST 승인 | Basic Auth·멱등 헤더·상태 확정 | 성공 | PASS | Toss provider/integration tests |
| PAY-009 | 중복 Callback | 이미 PAID | 동일 confirm | 저장 결과 반환 | 성공 | PASS | `returnsStoredPaidResultForSequentialConfirmationRetry` |
| PAY-010 | 잘못된 응답 | 주문·금액 불일치 | Provider 응답 처리 | 실패·상태 오염 방지 | 성공 | PASS | Toss provider/webhook tests |
| PAY-011 | 타임아웃 | 지연 Stub | 승인 요청 | 무한 재시도 없이 불확정 보존 | 성공 | PASS | Toss provider/service tests |
| PAY-012 | 조회 | 결제 키 | Provider 조회 | 상태·금액 확인 | 성공 | PASS | `retrievesAndFullyCancelsPayment` |
| PAY-013 | 전액 취소 | 승인 결제 | 취소 요청 | 전체 금액 취소 | Stub 성공 | PASS | 같은 Toss provider test |
| PAY-014 | 실제 토스 TEST 결제창 | TEST 키 | SDK 창 인증·서버 승인 | 실제 청구 없이 TEST 승인 | 키가 비어 있어 미실행 | BLOCKED | [수동 결과](report-evidence/manual-test-results.md) |

## 8. 배송·직거래

| ID | 요구사항 | 사전 조건 | 테스트 절차 | 예상 결과 | 실제 결과 | 상태 | 증거 |
|---|---|---|---|---|---|---|---|
| DEL-001 | 배송지 등록 | 수락된 배송 거래 | 결제 전 주소 입력 | 결제 버튼 활성화 | E2E 성공 | PASS | shipping E2E |
| DEL-002 | 배송지 수정 | 결제 전 주소 존재 | 수정 요청 | 새 값 반영 | 통합 테스트 성공 | PASS | `shippingAddressIsEditableBeforePayment...` |
| DEL-003 | 역할별 주소 노출 | 결제 전/후·구매자/판매자 | 거래 DTO 조회 | 결제 전 판매자 비노출, 조건부 마스킹 | 통합 테스트 성공 | PASS | CoreFlow shipping test |
| DEL-004 | 송장 | PAID 판매자 | 택배사·송장 등록 | SHIPPED | E2E 성공 | PASS | shipping E2E |
| DEL-005 | 배송 | 송장 등록 | 구매자 수령 처리 | DELIVERED | E2E 성공 | PASS | shipping E2E |
| DEL-006 | 직거래 제안 | PAID 직거래 | 장소·시간 입력 | 상대방에게 제안 표시 | E2E 성공 | PASS | direct E2E |
| DEL-007 | 직거래 수락 | 제안 존재 | 상대방 수락 | DIRECT_MEETING_PENDING | E2E 성공 | PASS | direct E2E |
| DEL-008 | 위치 숨김 | 완료 직거래 | 양측 상세 조회 | 장소 비노출 | E2E 성공 | PASS | direct E2E |
| DEL-009 | 구매 확정 | 배송/직거래 완료 조건 | 구매자 확정 | 거래 완료 | E2E 성공 | PASS | E2E 2종 |

## 9. 신고·관리자

| ID | 요구사항 | 사전 조건 | 테스트 절차 | 예상 결과 | 실제 결과 | 상태 | 증거 |
|---|---|---|---|---|---|---|---|
| ADM-001 | 신고 대상 검증 | 허위 대상 ID | 신고 제출 | 거부 | 별도 세부 실행 없음 | NOT_RUN | ReportService 코드 검토 |
| ADM-002 | 중복 신고 | 같은 신고자·대상·유형 | 두 번 제출 | DB/서비스에서 거부 | 제약 마이그레이션은 적용, 직접 위반 테스트 없음 | NOT_RUN | V4 migration |
| ADM-003 | 메시지 관계 | 관계없는 메시지 | 메시지 신고 | 거부 | 별도 세부 실행 없음 | NOT_RUN | ReportService 코드 검토 |
| ADM-004 | 신고 첨부 | 신고자·관리자·제3자 | 첨부 조회 | 당사자/관리자만 허용 | 통합 테스트 성공 | PASS | CoreFlow attachment test |
| ADM-005 | 관리자 승인 | 접수 신고 | 사유·조치 승인 | 처리·사용자 결과 표시 | E2E 성공 | PASS | report E2E |
| ADM-006 | 관리자 기각 | 접수 신고 | 기각 처리 | 사유와 결과 저장 | 별도 실행 없음 | NOT_RUN | 관리자 서비스 코드 검토 |
| ADM-007 | 제재 | 활성 사용자 | 관리자가 제재 | 기존 세션 폐기·재로그인 차단 | 통합 테스트 성공 | PASS | CoreFlow sanction test |
| ADM-008 | 일반 사용자 관리자 접근 | 일반 로그인 | `/admin` 접근 | 403 화면 | E2E 성공 | PASS | access-control E2E |
| ADM-009 | 분쟁 해결 | DISPUTED 거래 | 재개·완료·환불 | 이전 상태 복귀 또는 안전한 종결 | 단위 테스트 3건 성공 | PASS | DisputeResolutionTransactionServiceTest |
| ADM-010 | 감사 로그 | 관리자 작업 | 처리 후 로그 조회 | 행위·대상·사유 기록 | 전용 자동 테스트 미실행 | NOT_RUN | AuditLogService·관리자 UI 확인 |

## 10. 인프라·운영 보안

| ID | 요구사항 | 사전 조건 | 테스트 절차 | 예상 결과 | 실제 결과 | 상태 | 증거 |
|---|---|---|---|---|---|---|---|
| OPS-001 | Docker 재현 | Docker 사용 가능 | config·build·up | 전체 스택 정상 | 6 healthy + init 0 | PASS | execution-summary |
| OPS-002 | 운영 기본값 차단 | prod + 기본 Secret/Mock | 안전성 검사 | 기동 실패 | 단위 테스트 성공 | PASS | ProductionSafetyValidatorTest |
| OPS-003 | 토스 라이브 키 차단 | toss-test + live key | validator 실행 | 기동 실패 | 성공 | PASS | PaymentProviderConfigurationValidatorTest |
| OPS-004 | XFF 위조 방지 | 비신뢰 요청 | Forwarded header 제출 | 원격 주소 사용 | 성공 | PASS | ClientIpResolverTest |
| OPS-005 | Redis 장애 Rate Limit | Redis 장애 | 중요/일반 scope 호출 | 중요 fail-closed, 일반 fail-open | 성공 | PASS | RateLimitServiceTest |
| OPS-006 | 비밀정보 커밋 방지 | Git 추적 파일 | 키·개인 키 패턴 검색 | 실제 Secret 미검출 | 미검출 | PASS | final secret scan |
| OPS-007 | 보안 헤더 | Nginx 응답 | 헤더 확인 | 주요 5종 존재 | 존재 | PASS | HTTP smoke |

## 11. 결과 해석

자동화 테스트는 정상 동작뿐 아니라 객체 단위 권한, 상태 전이, 동시 수락·결제, 결제 응답 변조, 세션 폐기, 파일 위장과 같은 핵심 위험을 집중 검증한다. H2 대신 PostgreSQL Testcontainers를 사용해 partial unique·CHECK·잠금 등 실제 DB 동작을 확인하고, Redis Testcontainers로 서버 세션과 장애 정책을 검증했다. 외부 토스 API는 키와 네트워크 변동에 의존하지 않도록 Stub으로 계약 형태를 검증했다.

`NOT_RUN`은 실패가 아니라 이번 최종 실행에서 해당 세부 조합을 직접 증명하지 않았다는 뜻이다. 실제 토스 TEST 창은 키가 없어 `BLOCKED`, 모바일 프로젝트는 미실행이다. 다음 회귀 주기에는 중복 가입·로그인 실패·상품 소유자 수정/삭제·차단/공개채팅 정책·신고 허위 대상/기각·감사 로그와 Pixel 7 프로젝트를 우선 보완해야 한다.
