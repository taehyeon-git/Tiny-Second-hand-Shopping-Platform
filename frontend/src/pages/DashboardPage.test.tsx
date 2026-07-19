import { describe, expect, it } from 'vitest'
import { filterTradesByRole } from '../lib/tradeFilters'
import type { Trade } from '../types'

const trade = (id: number, buyerId: number, sellerId: number): Trade => ({
  id,
  productId: id,
  productTitle: `product-${id}`,
  buyerId,
  buyerNickname: `buyer-${buyerId}`,
  sellerId,
  sellerNickname: `seller-${sellerId}`,
  status: 'REQUESTED',
  tradeMethod: 'SHIPPING',
  agreedPrice: 1000,
  createdAt: '2026-01-01T00:00:00Z',
  history: [],
})

describe('filterTradesByRole', () => {
  const trades = [trade(1, 7, 8), trade(2, 9, 7), trade(3, 7, 10)]

  it('keeps only buyer transactions on purchases', () => {
    expect(filterTradesByRole(trades, 'buyer', 7).map((item) => item.id)).toEqual([1, 3])
  })

  it('keeps only seller transactions on sales', () => {
    expect(filterTradesByRole(trades, 'seller', 7).map((item) => item.id)).toEqual([2])
  })
})
