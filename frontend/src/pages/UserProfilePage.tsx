import { BadgeCheck, CalendarDays, MapPin, MessageSquareText, Star } from 'lucide-react'
import { useQuery } from '@tanstack/react-query'
import { useParams } from 'react-router-dom'
import { EmptyState } from '../components/EmptyState'
import { Loading } from '../components/Loading'
import { api } from '../lib/api'
import { shortDate } from '../lib/format'

interface Profile {
  id: number
  nickname: string
  bio?: string
  region?: string
  profileImageUrl?: string
  averageRating: number
  reviewCount: number
  joinedAt: string
}
interface Review {
  id: number
  reviewerNickname: string
  rating: number
  content: string
  createdAt: string
}

export function UserProfilePage() {
  const { userId } = useParams()
  const profile = useQuery({
    queryKey: ['user', userId],
    queryFn: () => api.get<Profile>(`/users/${userId}`).then((r) => r.data),
  })
  const reviews = useQuery({
    queryKey: ['reviews', userId],
    queryFn: () => api.get<Review[]>(`/reviews/users/${userId}`).then((r) => r.data),
  })
  if (profile.isLoading) return <Loading />
  if (!profile.data) return <div className="page-container">사용자를 찾을 수 없습니다.</div>
  const user = profile.data
  return (
    <div className="page-container profile-page">
      <section className="profile-hero">
        <div className="profile-avatar">{user.profileImageUrl ? <img src={user.profileImageUrl} alt="" /> : user.nickname[0]}</div>
        <div>
          <p className="eyebrow">NEIGHBOR PROFILE</p>
          <h1>{user.nickname} <BadgeCheck /></h1>
          <p>{user.bio || '좋은 물건과 다정한 거래를 이어가는 이웃입니다.'}</p>
          <div className="profile-meta">
            <span><MapPin /> {user.region || '지역 미설정'}</span>
            <span><CalendarDays /> {shortDate(user.joinedAt)} 가입</span>
          </div>
        </div>
        <div className="rating-card"><Star fill="currentColor" /><strong>{Number(user.averageRating).toFixed(1)}</strong><span>거래 후기 {user.reviewCount}개</span></div>
      </section>
      <section className="reviews-section">
        <div className="section-heading"><div><p className="eyebrow">REVIEWS</p><h2>이웃이 남긴 거래 후기</h2></div></div>
        {reviews.data?.length ? (
          <div className="review-list">{reviews.data.map((review) => (
            <article key={review.id}>
              <div><span className="mini-avatar">{review.reviewerNickname[0]}</span><p><strong>{review.reviewerNickname}</strong><small>{shortDate(review.createdAt)}</small></p><span className="review-stars">{'★'.repeat(review.rating)}{'☆'.repeat(5 - review.rating)}</span></div>
              <p>{review.content}</p>
            </article>
          ))}</div>
        ) : <EmptyState icon={MessageSquareText} title="아직 거래 후기가 없어요" description="거래가 완료되면 서로 후기를 남길 수 있어요." />}
      </section>
    </div>
  )
}
