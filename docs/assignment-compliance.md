# 과제 요구사항 충족표

## 판정 기준

- `충족`: 현재 코드·문서와 실행 결과로 요구사항을 확인함
- `대부분 충족`: 핵심은 확인했으나 운영 또는 일부 수동 검증이 남음
- `부분 충족`: 구현 또는 검증 범위가 제한적임
- `미충족`: 요구사항을 구현하지 않았거나 반대 증거가 있음
- `검증 불가`: 판단에 필요한 공식 원문 또는 외부 조건이 없음

## 요구사항 추적

| 과제 요구사항 | 충족 상태 | 구현·문서 근거 | 테스트·검증 근거 | 남은 사항 |
|---|---|---|---|---|
| ASG-01 플랫폼 요구사항에 맞는 개발 | 충족 | 회원·상품·검색·채팅·거래·결제·배송·직거래·후기·신고·관리자 모듈, [requirements.md](requirements.md) | 백엔드 65/65, 프런트 14/14, Chromium E2E 5/5 | 외부 본인인증·운영 PG는 과제 구현 범위 밖 |
| ASG-02 요구사항 분석 | 충족 | [requirements.md](requirements.md), [final-report.md](final-report.md)의 기능·비기능·행위자·사용 사례 | 요구사항별 코드와 체크리스트 교차 검토 | 공식 최소 요구사항 원문 별도 확인 필요 |
| ASG-03 시스템 설계 | 충족 | [architecture.md](architecture.md), [erd.md](erd.md), [transaction-state.md](transaction-state.md), Flyway V1~V5 | Compose 기동, Testcontainers 통합 테스트 | 운영 수평 확장 설계는 향후 과제 |
| ASG-04 구현 과정 | 충족 | 4개 주요 커밋의 실제 diff 분석, [git-history-summary.md](report-evidence/git-history-summary.md) | `main`과 `origin/main` 기준선 확인, 전체 빌드 성공 | 보고서 문서는 아직 커밋하지 않음 |
| ASG-05 체크리스트 | 충족 | [test-checklist.md](test-checklist.md) | PASS·NOT_RUN·BLOCKED를 분리해 실제 근거 기록 | NOT_RUN 항목은 추가 회귀 테스트 권장 |
| ASG-06 테스팅 | 대부분 충족 | JUnit 5, Testcontainers, Vitest, Testing Library, Playwright, Stub, [testing.md](testing.md) | Backend 65, frontend 14, Chromium E2E 5, Docker smoke PASS | Pixel 7 프로젝트와 실제 토스 TEST 창 수동 검증 미수행 |
| ASG-07 유지보수 | 대부분 충족 | [operations.md](operations.md), [final-report.md](final-report.md)의 변경·장애·백업·보안 유지보수 계획 | Flyway 마이그레이션, Docker 재현성 확인 | 자동 백업·복구 훈련, 중앙 관제는 계획 단계 |
| ASG-08 확인한 보안 약점 | 충족 | 13개 개선 항목과 초기 통제 구분, [security-improvement-report.md](security-improvement-report.md) | Git diff·현재 코드·보안 테스트 교차 확인 | OWASP 인증 또는 침투 테스트를 의미하지 않음 |
| ASG-09 보안 약점 개선 방법 | 충족 | 객체 인가, 세션 폐기, 비공개 저장, 결제 무결성, DB 제약, fail-fast 등 | 관련 단위·통합·동시성 테스트 통과 | 운영 TLS·Secret Manager·백업·관제 필요 |
| ASG-10 GitHub Public 공개 | 충족 | [공개 GitHub 저장소](https://github.com/taehyeon-git/Tiny-Second-hand-Shopping-Platform) | GitHub 공개 API에서 public·기본 브랜치 `main` 확인 | 제출 시 저장소 공개 상태 재확인 권장 |
| ASG-11 README 환경 설정 | 충족 | [README.md](../README.md), [.env.example](../.env.example), Mock·토스 TEST 설정 구분 | `docker compose config --quiet`, Compose build/up PASS | 실제 키는 각 테스트 PC의 추적 제외 `.env`에 별도 입력 |
| ASG-12 README 실행 방법 | 충족 | Docker 전체 실행, 로컬 개발, 테스트, 토스 TEST 수동 절차 기재 | 문서의 Docker 명령으로 전체 스택 healthy 확인 | OS별 셸 표기 차이는 사용자가 조정해야 함 |
| ASG-13 공식 최소 요구사항 | 검증 불가 | 저장소의 PDF·이미지·문서·메모 후보와 내용을 검색했으나 원문 미발견 | 공식 원문이 없어 항목별 대조 불가능 | 원문 확보 후 `MIN-001` 형식 추적표 추가 필요 |
| ASG-14 보안 약점 최소화 | 대부분 충족 | [security.md](security.md), [security-improvement-report.md](security-improvement-report.md) | 보안·권한·동시성·업로드·결제 테스트, 보안 헤더, 비밀정보 검사 | 운영 인프라 통제가 남아 있어 완전한 위험 제거를 주장하지 않음 |
| ASG-15 AI 도구 적극 활용 | 충족 | [ai-usage.md](ai-usage.md)에 ChatGPT·Codex 활용 단계와 검증 방법 기록 | 빌드·테스트·Docker·브라우저·Git diff로 AI 결과 검증 | 다른 AI 도구 사용은 확인되지 않음 |

## 공식 최소 요구사항 원문 부재

공식 과제 안내의 “다음 페이지 최소 요구사항” 원문은
현재 저장소 및 제공 자료에서 확인되지 않았다.

따라서 본 보고서는 현재 저장소의 요구사항 문서와
구현된 중고거래 플랫폼의 핵심 사용자 흐름을 기준으로 작성하였다.
공식 최소 요구사항 원문을 확보하면 부록의 요구사항 추적표에
해당 항목을 추가하여 최종 대조해야 한다.

## 종합 판정

15개 항목 중 11개는 `충족`, 3개는 운영·외부 환경 또는 추가 테스트 한계로 `대부분 충족`, 공식 원문이 없는 ASG-13은 `검증 불가`다. `미충족`으로 확정된 항목은 없지만, 이는 확인할 수 없는 공식 최소 요구사항까지 충족했다는 뜻이 아니다.
