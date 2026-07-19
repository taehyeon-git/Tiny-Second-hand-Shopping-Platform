import type { Trade } from '../types'

export type TransactionRole = 'all' | 'buyer' | 'seller'

export function filterTradesByRole(trades: Trade[], role: TransactionRole, userId: number) {
  if (role === 'buyer') return trades.filter((trade) => trade.buyerId === userId)
  if (role === 'seller') return trades.filter((trade) => trade.sellerId === userId)
  return trades
}
