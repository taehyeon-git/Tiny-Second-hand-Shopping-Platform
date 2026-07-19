# 거래 상태

상태 변경은 `TradeStatusPolicy`의 허용 그래프와 `TradeService`에서만 수행하고 모든 변경을 `transaction_status_histories`에 기록합니다.

```mermaid
stateDiagram-v2
  [*] --> REQUESTED
  REQUESTED --> REJECTED
  REQUESTED --> ACCEPTED
  REQUESTED --> CANCELLED
  ACCEPTED --> PAYMENT_PENDING
  PAYMENT_PENDING --> PAID
  PAYMENT_PENDING --> CANCELLED

  PAID --> PREPARING_SHIPMENT: 배송
  PREPARING_SHIPMENT --> SHIPPED
  SHIPPED --> DELIVERED
  DELIVERED --> PURCHASE_CONFIRMED

  PAID --> DIRECT_MEETING_PENDING: 직거래
  DIRECT_MEETING_PENDING --> PURCHASE_CONFIRMED
  PURCHASE_CONFIRMED --> COMPLETED

  PAID --> CANCEL_REQUESTED
  PREPARING_SHIPMENT --> CANCEL_REQUESTED
  CANCEL_REQUESTED --> REFUND_REQUESTED
  REFUND_REQUESTED --> REFUNDED

  PAID --> DISPUTED
  PREPARING_SHIPMENT --> DISPUTED
  SHIPPED --> DISPUTED
  DELIVERED --> DISPUTED
  DIRECT_MEETING_PENDING --> DISPUTED

  REJECTED --> [*]
  CANCELLED --> [*]
  REFUNDED --> [*]
  COMPLETED --> [*]
```

## 결제 흐름

```mermaid
sequenceDiagram
  actor B as 구매자
  participant API as PaymentService
  participant T as TradeService
  participant P as PaymentProvider
  participant D as PostgreSQL
  B->>API: 거래 ID, Idempotency-Key, 표시 금액
  API->>D: 짧은 트랜잭션으로 키 귀속·거래 잠금·서버 금액 검사 후 READY 저장
  API->>P: createPayment / confirmPayment
  P-->>API: providerPaymentId, PAID
  API->>D: 별도 짧은 트랜잭션으로 결제 PAID + 거래 PAID + 이력 저장
  API-->>B: 결제 DTO
  Note over P,API: Provider 호출 중 DB 잠금을 유지하지 않으며 실패 상태는 독립 트랜잭션에 보존
```

## 수락 동시성 정책

판매자가 하나를 수락하면 해당 상품 행을 잠그고 상태가 `ON_SALE`인지 확인합니다. 선택한 거래를 결제 대기로 바꾸고 상품은 `RESERVED`, 같은 상품의 나머지 `REQUESTED` 거래는 `REJECTED`로 전환합니다. 데이터베이스 부분 고유 인덱스가 애플리케이션 버그나 경합 상황에서도 활성 거래가 둘 생기는 것을 차단합니다.

## 취소·분쟁

- 결제 전 요청은 취소할 수 있고 상품 예약이 해제됩니다.
- 결제 후 취소는 `CANCEL_REQUESTED → REFUND_REQUESTED → REFUNDED`를 거치며 환불 이력을 남깁니다.
- 배송·직거래 중 문제는 `DISPUTED`로 전환하고 관리자 판단 전 임의 완료를 제한합니다. 관리자는 직전 상태로 재개, 완료, 결제 취소, 전액 환불 중 결과를 선택하며 거래·결제 상태와 이력을 함께 맞춥니다.
- 관리자의 예외 변경은 사유를 요구하고 변경 전후 상태를 감사 로그에 남깁니다.
