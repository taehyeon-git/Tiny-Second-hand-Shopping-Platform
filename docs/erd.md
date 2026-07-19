# ERD

아래는 주요 관계를 중심으로 한 ERD입니다. 전체 컬럼·제약·인덱스는 `backend/src/main/resources/db/migration`의 Flyway SQL이 기준입니다.

```mermaid
erDiagram
  USERS ||--|| USER_PROFILES : has
  USERS ||--o{ USER_BLOCKS : blocks
  USERS ||--o{ USER_SANCTIONS : receives
  USERS ||--o{ PRODUCTS : sells
  CATEGORIES ||--o{ PRODUCTS : classifies
  CATEGORIES ||--o{ CATEGORIES : contains
  PRODUCTS ||--o{ PRODUCT_IMAGES : has
  PRODUCTS ||--o{ PRODUCT_VIEWS : viewed
  USERS ||--o{ FAVORITES : saves
  PRODUCTS ||--o{ FAVORITES : saved
  PRODUCTS ||--o{ CHAT_ROOMS : discussed
  CHAT_ROOMS ||--o{ CHAT_ROOM_MEMBERS : contains
  CHAT_ROOMS ||--o{ CHAT_MESSAGES : contains
  USERS ||--o{ CHAT_MESSAGES : sends
  PUBLIC_CHAT_CHANNELS ||--o{ PUBLIC_CHAT_MEMBERS : contains
  PUBLIC_CHAT_CHANNELS ||--o{ PUBLIC_CHAT_MESSAGES : contains
  PRODUCTS ||--o{ TRANSACTIONS : traded
  USERS ||--o{ TRANSACTIONS : buys
  USERS ||--o{ TRANSACTIONS : sells
  TRANSACTIONS ||--o{ TRANSACTION_STATUS_HISTORIES : records
  TRANSACTIONS ||--o{ PAYMENTS : paid_by
  PAYMENTS ||--o{ PAYMENT_EVENTS : receives
  PAYMENTS ||--o{ REFUNDS : refunds
  TRANSACTIONS ||--o| DELIVERIES : ships
  TRANSACTIONS ||--o{ DIRECT_TRADE_SCHEDULES : schedules
  TRANSACTIONS ||--o{ REVIEWS : reviews
  USERS ||--o{ REPORTS : submits
  REPORTS ||--o{ REPORT_ATTACHMENTS : has
  TRANSACTIONS ||--o{ DISPUTES : disputes
  USERS ||--o{ NOTIFICATIONS : receives
  USERS ||--|| NOTIFICATION_PREFERENCES : configures
  USERS ||--o{ AUDIT_LOGS : acts
  USERS ||--o{ FRAUD_RISK_EVENTS : scored
  USERS ||--o{ RECOMMENDATION_EVENTS : generates

  USERS {
    bigint id PK
    varchar email UK
    varchar login_id UK
    varchar nickname UK
    varchar password_hash
    varchar role
    varchar status
    timestamptz last_login_at
    timestamptz deleted_at
  }
  PRODUCTS {
    bigint id PK
    bigint seller_id FK
    bigint category_id FK
    varchar title
    bigint price
    varchar condition
    varchar sale_status
    varchar trade_method
    bigint version
    timestamptz deleted_at
  }
  TRANSACTIONS {
    bigint id PK
    bigint product_id FK
    bigint buyer_id FK
    bigint seller_id FK
    varchar status
    bigint agreed_price
    varchar trade_method
    bigint version
  }
  PAYMENTS {
    bigint id PK
    bigint transaction_id FK
    varchar provider
    varchar provider_payment_id
    varchar provider_order_id UK
    varchar idempotency_key UK
    bigint amount
    varchar currency
    varchar status
    timestamptz expires_at
  }
  REPORTS {
    bigint id PK
    bigint reporter_id FK
    varchar target_type
    bigint target_id
    varchar report_type
    varchar status
    int risk_score
  }
```

## 핵심 데이터베이스 보장

- 이메일·로그인 ID·닉네임, 찜, 채팅방 조합, 리뷰, Webhook 이벤트 ID, 사용자당 유효 재설정 토큰과 신고자/대상 조합은 고유 제약으로 중복을 차단합니다.
- 활성 거래는 상품당 하나만 존재하도록 부분 고유 인덱스를 사용합니다.
- 거래당 READY/IN_PROGRESS/PAID 결제는 하나만 허용하고 Provider 주문번호와 `(provider, paymentKey)`도 고유합니다. 결제당 전액 환불은 하나만 허용하며 상태 문자열은 V4 CHECK 제약으로 애플리케이션 상태 집합과 맞춥니다.
- 거래 상태 변경은 별도 history 행으로 남고 결제/환불/Webhook은 각각 독립 이력을 보존합니다.
- 주요 목록 필드는 상태·시간·가격·지역·대상 기준 인덱스를 사용합니다.
