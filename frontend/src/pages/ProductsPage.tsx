import { Filter, PackageSearch, Search, SlidersHorizontal, X } from 'lucide-react'
import { FormEvent, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useSearchParams } from 'react-router-dom'
import { EmptyState } from '../components/EmptyState'
import { Loading } from '../components/Loading'
import { ProductCard } from '../components/ProductCard'
import { api } from '../lib/api'
import type { Category, Page, ProductSummary } from '../types'

export function ProductsPage() {
  const [params, setParams] = useSearchParams()
  const [filtersOpen, setFiltersOpen] = useState(false)
  const key = params.toString()
  const categories = useQuery({
    queryKey: ['categories'],
    queryFn: () => api.get<Category[]>('/categories').then((r) => r.data),
  })
  const products = useQuery({
    queryKey: ['products', key],
    queryFn: () => api.get<Page<ProductSummary>>('/products', { params: Object.fromEntries(params) }).then((r) => r.data),
  })

  function update(name: string, value: string) {
    const next = new URLSearchParams(params)
    if (value) next.set(name, value)
    else next.delete(name)
    next.delete('page')
    setParams(next)
  }

  function submitSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    update('keyword', String(data.get('keyword') ?? ''))
  }

  const activeCount = ['categoryId', 'minPrice', 'maxPrice', 'condition', 'tradeMethod', 'region']
    .filter((keyName) => params.has(keyName)).length

  return (
    <div className="page-container products-page">
      <header className="page-heading">
        <p className="eyebrow">MARKET</p>
        <div>
          <h1>동네 물건 둘러보기</h1>
          <p>필요한 물건을 검색하고 거래 방식과 상태를 꼼꼼히 비교해 보세요.</p>
        </div>
      </header>

      <form className="catalog-search" onSubmit={submitSearch}>
        <Search size={20} />
        <input name="keyword" defaultValue={params.get('keyword') ?? ''} placeholder="상품명이나 설명으로 검색" />
        <button type="submit">검색</button>
      </form>

      <div className="catalog-layout">
        <aside className={filtersOpen ? 'filter-panel open' : 'filter-panel'}>
          <div className="filter-title">
            <h2><SlidersHorizontal size={18} /> 필터</h2>
            <button className="icon-button mobile-only" onClick={() => setFiltersOpen(false)}><X /></button>
          </div>

          <label>
            카테고리
            <select value={params.get('categoryId') ?? ''} onChange={(e) => update('categoryId', e.target.value)}>
              <option value="">전체 카테고리</option>
              {(categories.data ?? []).map((category) => (
                <option key={category.id} value={category.id}>{category.name}</option>
              ))}
            </select>
          </label>
          <fieldset>
            <legend>가격 범위</legend>
            <div className="price-inputs">
              <input
                type="number"
                aria-label="최소 가격"
                placeholder="최소"
                value={params.get('minPrice') ?? ''}
                onChange={(e) => update('minPrice', e.target.value)}
              />
              <span>–</span>
              <input
                type="number"
                aria-label="최대 가격"
                placeholder="최대"
                value={params.get('maxPrice') ?? ''}
                onChange={(e) => update('maxPrice', e.target.value)}
              />
            </div>
          </fieldset>
          <label>
            상품 상태
            <select value={params.get('condition') ?? ''} onChange={(e) => update('condition', e.target.value)}>
              <option value="">전체 상태</option>
              <option value="NEW">새 상품</option>
              <option value="LIKE_NEW">사용감 거의 없음</option>
              <option value="GOOD">상태 좋음</option>
              <option value="FAIR">사용감 있음</option>
              <option value="POOR">수리·손질 필요</option>
            </select>
          </label>
          <label>
            거래 방식
            <select value={params.get('tradeMethod') ?? ''} onChange={(e) => update('tradeMethod', e.target.value)}>
              <option value="">모든 방식</option>
              <option value="DIRECT">직거래</option>
              <option value="SHIPPING">택배 거래</option>
            </select>
          </label>
          <label>
            지역
            <input
              value={params.get('region') ?? ''}
              onChange={(e) => update('region', e.target.value)}
              placeholder="예: 서울 마포구"
            />
          </label>
          <label className="check-label">
            <input
              type="checkbox"
              checked={params.get('includeSold') === 'true'}
              onChange={(e) => update('includeSold', e.target.checked ? 'true' : '')}
            />
            판매 완료 상품도 보기
          </label>
          <button className="button ghost" onClick={() => setParams({})}>필터 초기화</button>
        </aside>

        <section className="catalog-results">
          <div className="result-toolbar">
            <p><strong>{products.data?.totalElements ?? 0}</strong>개의 물건</p>
            <div>
              <button className="button filter-mobile" onClick={() => setFiltersOpen(true)}>
                <Filter size={17} /> 필터 {activeCount > 0 && <b>{activeCount}</b>}
              </button>
              <select aria-label="정렬" value={params.get('sort') ?? 'latest'} onChange={(e) => update('sort', e.target.value)}>
                <option value="latest">최신순</option>
                <option value="priceAsc">낮은 가격순</option>
                <option value="priceDesc">높은 가격순</option>
                <option value="views">조회순</option>
                <option value="favorites">찜순</option>
              </select>
            </div>
          </div>

          {products.isLoading ? <Loading /> : products.isError ? (
            <EmptyState
              icon={PackageSearch}
              title="상품을 불러오지 못했어요"
              description="잠시 후 다시 시도해 주세요."
              action={<button className="button secondary" onClick={() => products.refetch()}>다시 시도</button>}
            />
          ) : products.data?.content.length ? (
            <>
              <div className="product-grid compact">
                {products.data.content.map((product) => <ProductCard key={product.id} product={product} />)}
              </div>
              {products.data.totalPages > 1 && (
                <nav className="pagination" aria-label="페이지 이동">
                  {Array.from({ length: Math.min(products.data.totalPages, 8) }, (_, index) => (
                    <button
                      key={index}
                      className={products.data?.number === index ? 'active' : ''}
                      onClick={() => update('page', String(index))}
                    >
                      {index + 1}
                    </button>
                  ))}
                </nav>
              )}
            </>
          ) : (
            <EmptyState
              icon={PackageSearch}
              title="조건에 맞는 물건이 아직 없어요"
              description="검색어 또는 필터를 바꿔 다시 찾아보세요."
              action={<button className="button secondary" onClick={() => setParams({})}>전체 물건 보기</button>}
            />
          )}
        </section>
      </div>
    </div>
  )
}
