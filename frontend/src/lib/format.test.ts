import { conditionLabel, statusLabel, tradeLabel, won } from './format'

describe('Korean format helpers', () => {
  it('formats money and domain statuses consistently', () => {
    expect(won(1234567)).toBe('1,234,567원')
    expect(statusLabel('PAYMENT_PENDING')).toBe('결제 대기')
    expect(conditionLabel('LIKE_NEW')).toBe('사용감 거의 없음')
    expect(tradeLabel('BOTH')).toBe('직거래·택배')
  })
})
