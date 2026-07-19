# 보안

## 위협 모델과 통제

| 위협 | 통제 |
|---|---|
| 계정 탈취·무차별 대입 | BCrypt cost 12, Redis 로그인/가입 Rate Limit, 실패 횟수와 잠금, 정지 계정 차단 |
| 세션 탈취·고정 | HttpOnly/Lax 쿠키, 로그인 시 세션 ID 교체, Redis 만료, 비밀번호 변경·재설정/제재/탈퇴 시 사용자 전체 세션 폐기, 요청별 계정 상태·세션 버전 검사 |
| CSRF·CORS | Cookie CSRF token과 변경 요청 헤더, 환경변수 기반 정확한 Origin 허용 목록 |
| 수평 권한 상승 | 상품 소유자, 채팅 참여자, 거래·배송 당사자와 STOMP 목적지 멤버십을 Service에서 재검증 |
| 관리자 권한 상승 | `/api/admin/**`의 ROLE_ADMIN 검사와 프런트 라우트 가드, 감사 로그 |
| XSS·SQL Injection | Bean Validation, 위험 HTML 차단, React 기본 escaping, JPA parameter binding, 허용 목록 정렬, CSP |
| 악성 업로드 | JPEG/PNG만 허용, 확장자·MIME·magic bytes·ImageReader 형식 검사, SVG/이중 확장자/경로 차단, 해제 전 크기·총 픽셀 제한, 실패 파일 정리 |
| 결제 조작·재전송 | 서버 금액 재계산, 구매자 검사, 거래 잠금, 고유 orderId/paymentKey/Idempotency Key, Provider 호출/DB 경계 분리, Mock HMAC 및 토스 조회 재검증 Webhook 분리 |
| 공유 쿠키로 인한 계정 혼선 | 탭별 예상 사용자 ID, 서버 변경 요청 교차 검증, 응답 사용자 헤더 검증, 계정 변경 시 사용자 캐시 폐기 |
| 개인정보 노출 | 배송지·전화·직거래 위치 AES-GCM 암호화, 결제 전 판매자 배송지 비공개, 전화 마스킹, 신고 첨부 전용 비공개 저장소, 로그 미출력 |
| 도배·남용 | 로그인, 가입, 중복 확인, 재설정, 채팅, 신고, 결제별 Redis 고정 창 Rate Limit과 신뢰 프록시 IP 처리 |

Nginx와 Spring Security는 CSP, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`, 제한된 `Permissions-Policy`를 설정합니다.

## 비밀과 개인정보

- 저장소에는 운영 비밀을 넣지 않습니다. `.env.example`은 키 이름과 안전하지 않은 예시만 제공합니다.
- 토스 Client Key는 브라우저 전용, Secret Key는 서버 전용입니다. `live_*` 키는 항상 거부하고 `prod`에서는 Mock/Toss TEST Provider를 모두 거부합니다.
- 카드번호, 계좌 비밀번호, CVC, 본인 인증 원본은 수집·저장하지 않습니다.
- 비밀번호 원문·재설정 토큰·배송지·결제수단은 로그에 남기지 않습니다. 토큰은 SHA-256 해시로 저장합니다.
- 재설정 토큰은 사용자당 하나만 유효하며 URL fragment에서 프런트가 읽어 POST body로 전달한 뒤 주소 표시줄에서 제거합니다.
- 암호화 키를 변경하면 기존 암호문을 읽을 수 없으므로 운영에서는 KMS와 키 버전/회전 절차를 구성해야 합니다.
- 회원 탈퇴는 계정을 비활성화하고 개인 식별 필드를 익명화할 수 있는 정책 경계로 처리합니다. 거래·결제·감사 기록은 법적 보관 기간에 맞춰 별도 수명주기를 적용해야 합니다.

## 운영 전 체크리스트

1. TLS를 적용하고 `APP_COOKIE_SECURE=true`로 설정합니다.
2. DB/Redis/MinIO/암호화/Webhook 비밀을 Secret Manager에서 주입합니다.
3. MinIO 익명 정책이 꺼져 있는지 확인하고 사설 네트워크·서비스 계정 정책을 최소 권한으로 제한합니다.
4. CORS를 실제 서비스 Origin만으로 제한합니다.
5. 개발 시드와 `/api/dev/mailbox`가 없는 비-dev 프로파일을 사용합니다.
6. WAF·악성 이미지 스캔·중앙 로그·경보·DB/객체 백업을 구성합니다.
7. 외부 PG·SMTP·인증 Provider의 공식 서명 검증과 IP 정책을 해당 Adapter에 적용합니다.

## 보안 테스트

통합 테스트는 비회원 쓰기, 타인 상품/채팅/거래/배송 접근, 일반 회원 관리자 API, 세션 폐기, CSRF, XSS, SQL Injection 형태 문자열, 악성 이미지, 결제 금액과 배송지 역할별 노출을 검증합니다. 동시성 테스트는 중복 수락과 동일 Idempotency Key 결제를 실제 PostgreSQL/Redis에서 검증합니다.
