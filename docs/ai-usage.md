# AI 도구 활용 기록

## 1. 확인 가능한 도구

| 도구 | 확인 상태 | 활용 성격 |
|---|---|---|
| ChatGPT | 사용 확인 | 요구사항·설계·구현·문서 초안과 질의응답 보조 |
| Codex | 사용 확인 | 저장소 직접 분석, 구현 보완, 오류 진단, 테스트 실행, Git diff·보고서 검증 |
| GitHub Copilot | 확인되지 않음 | 사용했다고 기록하지 않음 |
| Cursor | 확인되지 않음 | 사용했다고 기록하지 않음 |
| Claude | 확인되지 않음 | 사용했다고 기록하지 않음 |

AI는 의사결정 주체가 아니라 개발·검토 보조 도구로 사용했다. 특정 코드 한 줄의 작성 주체를 Git 이력만으로 확정할 수 없으므로 아래 표는 확인 가능한 작업 단계와 활용 방식만 기록한다.

## 2. 활용 기록

| 단계 | AI 도구 | 요청 내용 | 생성·제안 결과 | 실제 반영 | 사람이 검증한 방법 |
|---|---|---|---|---|---|
| 요구사항 분석 | ChatGPT·Codex | 중고거래 플랫폼 범위와 보안 요구 정리 | 행위자, 기능·비기능 요구, 제약 초안 | `docs/requirements.md`와 보고서 구조 | 실제 화면·API·코드와 대조 |
| 기술 스택 선정 | ChatGPT | Spring Boot·React·PostgreSQL·Redis·MinIO 조합 검토 | 계층과 인프라 후보 | 저장소 구성에 반영 | 빌드와 Docker Compose 실행 |
| 시스템 구조 | ChatGPT·Codex | 모듈 경계, Provider, 상태 흐름 제안 | 인증·거래·결제·배송·신고 분리 | 패키지·서비스·문서 | 의존관계와 현재 소스 리뷰 |
| DB 설계 | ChatGPT·Codex | 거래·결제·신고 무결성 제약 검토 | Flyway와 unique/CHECK 제안 | V1~V5 migration | PostgreSQL Testcontainers 적용 |
| 기능 구현 | ChatGPT·Codex | 회원·상품·채팅·거래·관리자 기능 개발 보조 | DTO·서비스·UI 코드 초안·수정 | 현재 전체 플랫폼 | JUnit·Vitest·E2E·수동 화면 확인 |
| 오류 분석 | Codex | FormData 오류, 세션 계정 혼선, 권한 오류, Docker unhealthy 원인 분석 | DOM form 처리, 세션 식별, 설정 fail-fast 원인 | 관련 후속 커밋과 실행 절차 | 재현, 로그, 회귀 테스트 |
| 보안 감사 | ChatGPT·Codex | 객체 권한, 세션, 파일, 결제, 운영 설정 점검 | 위험 목록과 우선순위 | SEC-001~013 중 코드로 확인된 항목 | 초기/후속 Git diff와 현재 코드 대조 |
| 보안 개선 | Codex | STOMP 인가, 세션 폐기, private storage, Rate Limit 보완 | 구현·테스트 변경 | `e15272e` 중심 변경 | 65개 백엔드 테스트와 E2E |
| 테스트 생성 | ChatGPT·Codex | 단위·통합·동시성·프런트 테스트 시나리오 | 테스트 클래스와 경계값 | backend 23 suites, frontend 8 files | 실제 clean test 실행 |
| E2E 시나리오 | Codex | 배송·직거래·신고·접근 제어·세션 흐름 | Playwright 시나리오 | 5개 spec | Chromium 5/5 실행 |
| 토스 TEST 연동 | ChatGPT·Codex | SDK v2·승인·Webhook·키 분리 검토 | Provider와 Callback/Stub 테스트 | `6675819` | Stub 단위·통합 테스트, TEST/live validator |
| 코드 리뷰 | Codex | 커밋별 변경과 보안 경계 확인 | 누락·남은 위험 식별 | README 보정과 보고서 | `git show`, `git diff`, 테스트 결과 대조 |
| 문서 작성 | ChatGPT·Codex | README·기술 문서·최종 보고서 구성 | 설명과 표 초안 | `docs/` 문서 | 명령 재실행, 링크·수치·Secret 검사 |

## 3. 사람의 검증

AI 제안을 실제 반영하기 전에 또는 반영 후 다음 방법으로 검증했다.

- 현재 소스와 Git diff를 직접 확인해 문서와 구현의 일치 여부를 점검했다.
- 백엔드 `clean test` 65개와 `build`를 실행했다.
- 프런트엔드 lint, Vitest 14개, production build를 실행했다.
- Docker Compose를 build/up하고 health endpoint와 API를 확인했다.
- Playwright Chromium에서 핵심 사용자 흐름 5개를 실행했다.
- 토스 자동 테스트가 실제 외부 API가 아니라 로컬 HTTP Stub임을 구분했다.
- 추적 파일에 실제 키·개인 키가 없는지 검사했다.
- 공식 최소 요구사항 원문이 없다는 사실을 숨기거나 임의로 구성하지 않았다.

## 4. 장점과 한계

AI는 반복 코드와 문서 초안을 빠르게 만들고, 누락 요구사항·경계값·보안 테스트 아이디어를 넓히며, 긴 로그와 커밋 diff에서 오류 원인을 찾는 데 유용했다. 특히 구매자·판매자 동시 흐름과 결제/상태 전이처럼 조합이 많은 영역의 체크리스트를 체계화하는 데 효과가 있었다.

반면 존재하지 않는 API를 제안하거나, 테스트를 실행하지 않은 채 완료로 판단하거나, 외부 결제의 최신 계약과 맞지 않는 예시를 만들 수 있다. 또한 보안상 약한 기본값, 과도한 구현 범위, 코드와 문서의 불일치를 만들 가능성이 있다. 따라서 AI 출력 자체는 검증 증거가 아니며 실행 결과와 현재 소스가 최종 판단 기준이다.

## 5. 학업 윤리

AI 도구는 개발 보조와 검토 도구로 활용하였으며,
최종 설계 선택, 코드 반영, 보안 판단, 테스트 실행과 결과 확인은
개발자가 직접 수행하였다.

AI가 생성한 결과를 무비판적으로 사용하지 않고
빌드·테스트·코드 리뷰를 통해 검증하였다.
