# Git 및 구현 이력 요약

## 1. 저장소 기준선

| 항목 | 확인값 |
|---|---|
| 저장소 | [taehyeon-git/Tiny-Second-hand-Shopping-Platform](https://github.com/taehyeon-git/Tiny-Second-hand-Shopping-Platform) |
| 공개 여부 | Public |
| 기본 브랜치 | `main` |
| 보고서 분석 커밋 | `667581950ae4bc41a0b32e6aed9e313da5c0646d` |
| 원격 동기화 | 분석 시작 시 `HEAD == origin/main` |
| 보고서 작업 정책 | 문서 및 증거 파일만 생성, 커밋·푸시하지 않음 |

GitHub 공개 여부와 기본 브랜치는 2026-07-19에 GitHub 공개 API로 확인했다. 이 문서에 기록한 구현 변화는 Git 커밋 diff와 현재 소스의 교차 검토 결과다.

## 2. 주요 커밋

### 2.1 `e378439` — Implement secure second-hand marketplace

- 변경 규모: 226 files, 20,576 insertions
- Spring Boot·React 기반 단일 저장소의 초기 완성본
- 인증·회원·상품·검색·찜·채팅·구매 요청·결제·배송·직거래·후기·신고·관리자 기능 구현
- PostgreSQL, Redis, MinIO, Nginx, Docker Compose 구성
- BCrypt, 서버 세션, CSRF, CSP, 세션 고정 방지, 감사 로그 등 초기 보안 통제 포함
- README와 요구사항·아키텍처·ERD·API·보안·테스트·운영 문서 작성

### 2.2 `8bd2368` — Fix session identity and shipping checkout flow

- 변경 규모: 28 files, +696/-42
- 브라우저 탭 간 인증 사용자 불일치 감지와 클라이언트 캐시 정합성 보완
- 판매자 수락 직후 권한 오류가 발생하던 흐름을 세션 사용자 기준으로 정리
- 배송 거래를 `배송지 입력 → 결제 → 판매자 송장 등록` 순서로 변경
- 배송지 마스킹·노출 시점과 관련 백엔드·프런트엔드·E2E 테스트 보강
- 채팅 레이아웃과 화면 상태 처리 개선

### 2.3 `e15272e` — Harden security and transaction flows

- 변경 규모: 91 files, +3,297/-382
- STOMP 연결·구독·발행 권한 검증과 세션 사용자 검증 강화
- 계정 상태·세션 버전 기반 강제 로그아웃, 비밀번호 변경·탈퇴·제재 세션 폐기
- 운영 프로필 안전 설정 검사, 신뢰 프록시와 클라이언트 IP 검증, Redis Rate Limit 정책
- 신고 첨부 파일 비공개 저장과 권한 기반 다운로드
- 이미지 실제 형식·크기·차원 검사, 공개/비공개 저장소 분리
- 결제 준비·완료 트랜잭션 경계와 분쟁 상태 전이 서비스 보강
- Flyway V3·V4 제약조건 및 보안·동시성·통합 테스트 추가

### 2.4 `6675819` — Integrate Toss Payments test flow

- 변경 규모: 51 files, +2,548/-38
- 토스페이먼츠 SDK v2 TEST 결제창 Provider 추가
- 서버 결제 준비, 성공·실패 Callback, 승인, 조회, 취소, Webhook 재검증 구현
- 서버 저장 금액·주문번호 검증, Idempotency와 중복 Webhook 방지
- 결제 결과 페이지와 Provider별 UI 표시 추가
- Flyway V5 결제 Provider 식별자·주문번호·통화·만료 시각 제약조건 추가
- 토스 HTTP Stub 단위·통합 테스트와 구현 보고서 추가

## 3. 변화의 성격

초기 커밋은 전체 기능과 기본 보안을 한 번에 구성했다. 이후 세 커밋은 새 범위 확장보다 실제 사용 중 발견된 인증 정합성·거래 순서·권한·보안 경계·결제 Provider 교체 가능성을 보완하는 방향이다.

```mermaid
flowchart LR
    A["e378439\n전체 플랫폼 기준선"] --> B["8bd2368\n세션 정합성·배송지 선입력"]
    B --> C["e15272e\n보안·거래 트랜잭션 강화"]
    C --> D["6675819\n토스 TEST Provider"]
```

## 4. 제출 시 주의사항

- 본 보고서 파일은 위 분석 커밋 이후 로컬 작업 트리에 생성되며 자동으로 GitHub에 반영되지 않는다.
- 제출 전에 작성자 정보와 과목 정보를 입력하고, 필요하면 사용자가 직접 검토 후 커밋해야 한다.
- 실제 키가 든 `.env`, 운영 인증서, 개인 키, 데이터 덤프는 커밋 대상이 아니다.
