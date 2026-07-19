# 운영

## 프로파일

- `dev`: 개발 계정·샘플 데이터와 Console Mailbox를 활성화합니다.
- `docker,dev`: 전체 Compose 기본값입니다. 외부 서비스는 Mock, 저장소는 MinIO입니다.
- `prod`: Swagger와 개발 API를 비활성화하고 Actuator를 health/info로 제한합니다. Mock/Console Provider, 기본·짧은 비밀값 또는 개발 시드가 있으면 기동에 실패합니다.

## 시작과 상태 확인

```powershell
docker compose up --build -d
docker compose ps
docker compose logs -f backend
```

Nginx `/healthz`, Spring `/actuator/health/liveness`, `/actuator/health/readiness`를 로드밸런서 Probe로 사용합니다. Backend는 PostgreSQL·Redis·MinIO 초기 버킷 완료 후 시작합니다.

## 로그와 관측성

- 백엔드 로그는 `time`, `level`, `requestId`, `logger`, `message` 순서의 한 줄 일반 텍스트 형식입니다. JSON 로그라고 가정하지 않습니다.
- 외부 `X-Request-Id`는 안전한 형식만 허용하고 없으면 서버가 생성해 응답에도 반환합니다.
- 개발 프로필 Actuator는 health, info, metrics만 노출하고, `prod`는 health와 info만 노출합니다. Prometheus registry는 추가하지 않았습니다.
- 로그인 실패, 결제 상태, 신고 처리와 관리자 변경은 보안/감사 이벤트로 남깁니다.

## 백업과 복구

- PostgreSQL: 일일 논리 백업과 WAL 기반 시점 복구를 권장합니다. 복구 훈련으로 Flyway 버전과 데이터 정합성을 확인합니다.
- MinIO: 버킷 버전 관리와 별도 장애 도메인 복제를 사용합니다. DB의 `storage_key`와 객체를 함께 보존합니다.
- Redis: 세션과 Rate Limit은 재생성 가능한 데이터입니다. AOF는 로컬 편의용이며 운영 복구의 원장은 PostgreSQL입니다.
- 암호화 키: 데이터 백업과 별도로 버전·접근 정책을 갖춘 KMS에 보관합니다.

## 배포

1. CI에서 backend test, frontend lint/test/build, Playwright를 통과시킵니다.
2. 변경 불가능한 이미지 태그로 backend/frontend를 빌드하고 취약점 스캔합니다.
3. Flyway 호환성을 확인하고 DB 백업을 생성합니다.
4. 새 인스턴스를 readiness 통과 후 트래픽에 편입합니다.
5. 오류율·응답 지연·결제 실패·WebSocket 연결을 관찰하고 필요 시 이전 이미지로 롤백합니다.

다중 인스턴스에서는 Spring simple broker를 외부 STOMP broker로 바꾸고, 세션은 공용 Redis, 파일은 공용 S3/MinIO, Nginx/WebSocket idle timeout은 3600초 이상으로 맞춥니다.

## 신고 처리 흐름

```mermaid
flowchart TD
  A["회원이 대상·유형·사유 신고"] --> B["중복·Rate Limit·대상 검증"]
  B --> C["위험 신호와 누적 점수 계산"]
  C --> D{"임시 숨김 기준 초과?"}
  D -->|예| E["콘텐츠 임시 숨김"]
  D -->|아니오| F["관리자 검토 큐"]
  E --> F
  F --> G{"관리자 결정"}
  G -->|승인| H["경고·숨김·삭제·기간/영구 정지"]
  G -->|기각| I["기각 사유 기록"]
  H --> J["제재·감사 로그·결과 알림"]
  I --> J
```

## 장애 대응

- DB 장애: 쓰기를 중단하고 복구 우선, 결제 Provider 상태와 로컬 결제 상태를 대조합니다.
- Redis 장애: 로그인·비밀번호 재설정·결제 Rate Limit은 실패 폐쇄하고, 채팅 같은 비핵심 범위는 가용성을 위해 실패 개방합니다. 실패 횟수는 `tiny_market_rate_limit_backend_failures` 지표와 로그에 남습니다.
- MinIO 장애: 상품 메타데이터 저장과 파일 저장을 분리해 고아 객체/행 정리 작업을 수행합니다.
- Webhook 지연: `payment_events`의 providerEventId와 payload hash로 재처리하며 서명 불일치는 처리하지 않습니다.
- 의심 계정: 자동 영구 정지하지 않고 위험 이벤트와 신고 증거를 검토한 뒤 사유를 포함해 제재합니다.
