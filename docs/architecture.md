# 아키텍처

## 시스템 구성

```mermaid
flowchart LR
  U["웹·모바일 브라우저"] --> N["Nginx :80"]
  N -->|"SPA·정적 자원"| F["React / Vite"]
  N -->|"/api, /actuator"| B["Spring Boot API"]
  N -->|"/ws Upgrade"| W["Spring STOMP WebSocket"]
  B --> P[("PostgreSQL")]
  B --> R[("Redis 세션·Rate Limit")]
  B --> M[("MinIO 이미지")]
  B --> PP["PaymentProvider"]
  B --> EP["EmailService"]
  B --> IP["IdentityVerificationProvider"]
  PP --> PM["Mock / Toss TEST Adapter"]
  EP --> EM["Console Mailbox / SMTP"]
  IP --> IM["Mock / 외부 인증 Adapter"]
```

Backend는 기능별 패키지(`auth`, `product`, `chat`, `trade`, `payment`, `delivery`, `report`, `admin`)로 나누고 Controller는 DTO 검증과 호출만 담당합니다. 거래 상태, 금지 상품, 위험 점수와 권한은 Service/Policy 계층에서 판정합니다. JPA Entity는 API에 직접 노출하지 않습니다.

## 회원가입 흐름

```mermaid
sequenceDiagram
  actor U as 사용자
  participant F as React
  participant A as AuthController
  participant L as Redis RateLimit
  participant D as PostgreSQL
  U->>F: 회원가입 폼 제출
  F->>A: POST /api/auth/signup + CSRF
  A->>L: IP 기준 가입 빈도 검사
  A->>A: Bean Validation / 비밀번호 정책
  A->>D: 이메일·ID·닉네임 중복 검사
  A->>D: BCrypt 해시 사용자·프로필 저장
  A-->>F: 201 사용자 DTO
```

## 상품 등록 흐름

```mermaid
sequenceDiagram
  actor S as 판매자
  participant F as React
  participant P as ProductService
  participant K as ProductPolicy
  participant I as ImageUploadService
  participant O as MinIO
  participant D as PostgreSQL
  S->>F: 상품 정보·사진 입력
  F->>P: POST /api/products
  P->>K: 금지 키워드·개인정보·XSS 검사
  P->>D: 소유자와 상품 저장
  loop 최대 8장
    F->>I: multipart 이미지 업로드
    I->>I: 확장자·MIME·시그니처·ImageIO 검사
    I->>I: 임의 키·썸네일 생성
    I->>O: 원본·썸네일 저장
    I->>D: 이미지 메타데이터 저장
  end
```

## 설계 결정

- 인증: JWT 대신 서버가 즉시 폐기할 수 있는 Redis 세션을 사용합니다.
- 동시성: 판매자 수락 시 거래와 상품을 비관적으로 잠그고 활성 거래에 부분 고유 인덱스를 적용합니다.
- 파일: 파일 바이트를 애플리케이션에서 검증한 뒤 저장하고, 외부에 저장 경로를 직접 신뢰하지 않습니다.
- 개인정보: 배송지·전화·직거래 장소는 AES-GCM으로 암호화하고 당사자에게만 복호화합니다.
- 확장 지점: 결제·메일·본인 인증·저장소 구현을 인터페이스 뒤로 격리합니다.
