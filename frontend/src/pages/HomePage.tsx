import { ArrowRight, BadgeCheck, MapPin, ShieldCheck, Sparkles } from 'lucide-react'
import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { ProductCard } from '../components/ProductCard'
import { Loading } from '../components/Loading'
import { api } from '../lib/api'
import type { Category, Page, ProductSummary } from '../types'

export function HomePage() {
  const products = useQuery({
    queryKey: ['products', 'home'],
    queryFn: () =>
      api.get<Page<ProductSummary>>('/products', { params: { size: 8, sort: 'latest' } }).then((r) => r.data),
  })
  const popular = useQuery({
    queryKey: ['products', 'popular'],
    queryFn: () =>
      api.get<Page<ProductSummary>>('/products', { params: { size: 4, sort: 'favorites' } }).then((r) => r.data),
  })
  const categories = useQuery({
    queryKey: ['categories'],
    queryFn: () => api.get<Category[]>('/categories').then((r) => r.data),
  })

  return (
    <>
      <section className="hero">
        <div className="hero-inner">
          <div className="hero-copy">
            <p className="eyebrow"><Sparkles size={16} /> 물건의 두 번째 시작</p>
            <h1>가까운 이웃과<br /><em>안심하고</em> 다시 거래해요.</h1>
            <p>
              채팅부터 결제, 배송, 후기까지 한곳에서.<br />
              우리 동네의 좋은 물건을 발견해 보세요.
            </p>
            <div className="hero-actions">
              <Link className="button primary" to="/products">동네 물건 둘러보기 <ArrowRight size={18} /></Link>
              <Link className="button secondary" to="/products/new">내 물건 판매하기</Link>
            </div>
            <div className="trust-row" aria-label="서비스 특징">
              <span><ShieldCheck size={17} /> 안전 결제</span>
              <span><BadgeCheck size={17} /> 거래 후기</span>
              <span><MapPin size={17} /> 지역 기반</span>
            </div>
          </div>

          <div className="hero-showcase" aria-label="인기 상품 미리보기">
            <div className="showcase-orbit orbit-one" />
            <div className="showcase-orbit orbit-two" />
            {(popular.data?.content ?? []).slice(0, 3).map((product, index) => (
              <Link className={`floating-product floating-${index + 1}`} key={product.id} to={`/products/${product.id}`}>
                <div>
                  {product.thumbnailUrl
                    ? <img src={product.thumbnailUrl} alt="" />
                    : <span className="mini-placeholder">다시</span>}
                </div>
                <p>{product.title}</p>
              </Link>
            ))}
            <div className="hero-seal">
              <strong>오늘도</strong>
              <span>새로운 물건이<br />기다리고 있어요</span>
            </div>
          </div>
        </div>
      </section>

      <section className="home-section category-section">
        <div className="section-heading">
          <div><p className="eyebrow">CATEGORY</p><h2>어떤 물건을 찾으세요?</h2></div>
          <Link to="/products">전체 보기 <ArrowRight size={17} /></Link>
        </div>
        <div className="category-chips">
          {(categories.data ?? []).map((category, index) => (
            <Link
              key={category.id}
              className={`category-chip chip-${(index % 6) + 1}`}
              to={`/products?categoryId=${category.id}`}
            >
              <span>{category.name.slice(0, 1)}</span>
              {category.name}
            </Link>
          ))}
        </div>
      </section>

      <section className="home-section">
        <div className="section-heading">
          <div><p className="eyebrow">JUST IN</p><h2>방금 올라온 동네 물건</h2><p>가까운 곳에서 새 주인을 기다리고 있어요.</p></div>
          <Link to="/products?sort=latest">더 보기 <ArrowRight size={17} /></Link>
        </div>
        {products.isLoading ? (
          <Loading />
        ) : (
          <div className="product-grid">
            {(products.data?.content ?? []).map((product) => <ProductCard key={product.id} product={product} />)}
          </div>
        )}
      </section>

      <section className="safety-banner">
        <div>
          <span className="safety-icon"><ShieldCheck /></span>
          <div>
            <p className="eyebrow">SAFE TRADE</p>
            <h2>거래가 처음이어도 걱정하지 마세요.</h2>
            <p>결제 금액은 서버에서 다시 확인하고, 신고와 분쟁 과정은 운영 기록으로 남깁니다.</p>
          </div>
        </div>
        <Link className="button light" to="/terms">안전 거래 원칙 보기</Link>
      </section>
    </>
  )
}
