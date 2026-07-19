# 화면 및 사용자 흐름 검증 결과

## 1. 검증 방법

2026-07-19에 Mock Provider로 Docker Compose 전체 스택을 실행한 뒤 HTTP 스모크 테스트와 Playwright Chromium E2E를 수행했다. 보고서 화면은 Playwright의 임시 캡처 보조 시나리오로 실제 로컬 UI를 탐색해 생성했으며, 보조 파일은 캡처 후 삭제했다. 캡처 보조 시나리오는 제품의 정규 E2E 테스트 수에 포함하지 않는다.

화면 데이터는 보고서 전용 합성 데이터다. 이름, 전화번호, 주소, 상품명은 실제 개인정보나 실거래 정보가 아니다.

## 2. 스모크 결과

| ID | 항목 | 기대 결과 | 실제 결과 | 상태 |
|---|---|---|---|---|
| MAN-001 | Nginx 헬스 | `/healthz` HTTP 200 | HTTP 200 | PASS |
| MAN-002 | Backend 헬스 | `/actuator/health`가 `UP` | `UP` | PASS |
| MAN-003 | 홈 SPA | `/` HTTP 200 및 화면 렌더링 | HTTP 200, 홈 캡처 완료 | PASS |
| MAN-004 | 상품 API | 페이지 응답 | 1개 반환, 당시 전체 4개 | PASS |
| MAN-005 | 보안 헤더 | CSP 등 주요 헤더 존재 | 5종 확인 | PASS |
| MAN-006 | Compose 서비스 | 핵심 서비스 정상 | 6개 healthy, init 1개 exit 0 | PASS |

## 3. 브라우저 핵심 흐름

| ID | 시나리오 | 검증 내용 | 상태 | 근거 |
|---|---|---|---|---|
| MAN-101 | 접근 제어 | 비로그인·일반 사용자의 보호/관리자 라우트 차단 | PASS | 정규 E2E `access control` |
| MAN-102 | 세션 사용자 정합성 | 탭의 기대 사용자와 서버 세션 사용자가 달라질 때 전환 감지 | PASS | 정규 E2E `session identity` |
| MAN-103 | 배송 거래 | 요청→수락→배송지→Mock 결제→송장→배송→구매확정→완료 | PASS | 정규 E2E `full shipping trade` |
| MAN-104 | 직거래 | 요청→수락→결제→만남→구매확정→완료 | PASS | 정규 E2E `direct trade` |
| MAN-105 | 신고 | 신고 작성과 관리자 화면 반영 | PASS | 정규 E2E `report flow` |
| MAN-106 | 실제 토스 TEST 창 | 외부 토스 TEST 결제창 인증·승인 | BLOCKED | 보고서 시점 로컬 TEST 키가 비어 있음 |
| MAN-107 | 토스 자동 검증 | Stub 기반 준비·승인·조회·Webhook·취소 | PASS | 백엔드 관련 단위·통합 테스트 |
| MAN-108 | 모바일 Pixel 7 | Playwright 모바일 프로젝트 | NOT_RUN | 이번 실행은 Chromium만 지정 |

## 4. 화면 증거

| 번호 | 화면 | 파일 | 확인 내용 |
|---:|---|---|---|
| 1 | 홈 | [01-home.png](../images/report/01-home.png) | 헤더, 검색, 상품 영역, 반응형 기본 레이아웃 |
| 2 | 상품 목록 | [02-product-list.png](../images/report/02-product-list.png) | 상품 카드와 목록 탐색 |
| 3 | 상품 상세 | [03-product-detail.png](../images/report/03-product-detail.png) | 상품 정보와 거래 진입 |
| 4 | 1:1 채팅 | [04-chat.png](../images/report/04-chat.png) | 채팅방과 발신자 구분 UI |
| 5 | 구매 요청 | [05-purchase-request.png](../images/report/05-purchase-request.png) | 거래 방식·요청 상태 |
| 6 | 결제 대기 | [06-payment.png](../images/report/06-payment.png) | 결제 전 배송지 등록, Mock Provider 표시 |
| 7 | 배송 처리 | [07-delivery.png](../images/report/07-delivery.png) | 결제 후 판매자 송장 및 배송 흐름 |
| 8 | 직거래 | [08-direct-trade.png](../images/report/08-direct-trade.png) | 직거래 만남·확정 흐름 |
| 9 | 신고 | [09-report.png](../images/report/09-report.png) | 신고 작성과 상태 확인 |
| 10 | 관리자 | [10-admin.png](../images/report/10-admin.png) | 운영 현황, 신고·거래·결제 관리 진입점 |

## 5. 캡처 중 관찰과 처리

- 첫 캡처에서 익명 상품 목록의 로딩 상태가 끝나지 않아 해당 캡처를 로그인 사용자 기준 직접 URL 탐색으로 다시 생성했다. 정규 접근 제어 E2E와 상품 API는 별도로 통과했다.
- 관리자 캡처의 최초 보조 locator가 실제 제목 `운영 현황` 대신 `관리자`를 기다려 실패했다. locator를 실제 화면 제목에 맞춘 뒤 관리자 전용 캡처를 재실행해 성공했다.
- 위 두 건은 임시 보고서 캡처 코드의 대기 조건 문제이며 정규 5개 E2E 결과에는 포함되지 않는다. 제품 결함으로 확정할 근거는 없지만 익명 목록 로딩 상태는 향후 별도 수동 재확인이 바람직하다.

## 6. 결론

Mock 환경에서 과제의 핵심 구매자·판매자·관리자 흐름은 브라우저 자동화로 재현되었다. 실제 외부 토스 TEST 결제는 키 부재로 수행하지 않았으므로 `토스 결제 기능 구현 및 Stub 검증 완료`와 `외부 TEST 결제창 수동 검증 미수행`을 구분해 기록한다.
