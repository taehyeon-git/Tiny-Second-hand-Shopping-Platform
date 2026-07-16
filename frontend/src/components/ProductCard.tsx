import { Heart, MapPin } from 'lucide-react'
import { Link } from 'react-router-dom'
import { conditionLabel, shortDate, won } from '../lib/format'
import type { ProductSummary } from '../types'
import { StatusBadge } from './StatusBadge'

export function ProductCard({ product }: { product: ProductSummary }) {
  return (
    <article className="product-card">
      <Link to={`/products/${product.id}`} aria-label={`${product.title} 상세 보기`}>
        <div className="product-image-wrap">
          {product.thumbnailUrl ? (
            <img src={product.thumbnailUrl} alt={`${product.title} 상품 사진`} loading="lazy" />
          ) : (
            <div className="image-placeholder" aria-hidden="true">
              <span>다시</span>
            </div>
          )}
          <StatusBadge status={product.saleStatus} />
        </div>
        <div className="product-card-body">
          <h3>{product.title}</h3>
          <strong>{won(product.price)}</strong>
          <p className="product-meta">
            <span><MapPin size={14} />{product.region}</span>
            <span>{shortDate(product.createdAt)}</span>
          </p>
          <div className="product-card-foot">
            <span>{conditionLabel(product.condition)}</span>
            <span><Heart size={14} /> {product.favoriteCount}</span>
          </div>
        </div>
      </Link>
    </article>
  )
}
