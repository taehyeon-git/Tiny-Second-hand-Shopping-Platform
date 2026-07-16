import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { ProductCard } from './ProductCard'
import type { ProductSummary } from '../types'

const product: ProductSummary = {
  id: 7,
  title: '후지필름 미러리스 카메라',
  price: 690000,
  condition: 'GOOD',
  saleStatus: 'ON_SALE',
  region: '서울 마포구',
  tradeMethod: 'BOTH',
  viewCount: 15,
  favoriteCount: 3,
  thumbnailUrl: '/camera.jpg',
  createdAt: '2026-07-17T00:00:00Z',
}

describe('ProductCard', () => {
  it('shows product identity, formatted price, status, and accessible link', () => {
    render(<MemoryRouter><ProductCard product={product} /></MemoryRouter>)

    expect(screen.getByText(product.title)).toBeInTheDocument()
    expect(screen.getByText('690,000원')).toBeInTheDocument()
    expect(screen.getByText('판매 중')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: `${product.title} 상세 보기` })).toHaveAttribute('href', '/products/7')
    expect(screen.getByRole('img', { name: `${product.title} 상품 사진` })).toBeInTheDocument()
  })
})
