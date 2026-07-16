import { BellRing, ChevronDown } from 'lucide-react'
import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Loading } from '../components/Loading'
import { api } from '../lib/api'
import { shortDate } from '../lib/format'

interface Announcement {
  id: number
  title: string
  content: string
  pinned: boolean
  createdAt: string
}

export function AnnouncementsPage() {
  const [open, setOpen] = useState<number | null>(null)
  const announcements = useQuery({
    queryKey: ['announcements'],
    queryFn: () => api.get<Announcement[]>('/announcements').then((r) => r.data),
  })
  return (
    <div className="page-container narrow">
      <header className="page-heading">
        <p className="eyebrow">NOTICE</p>
        <div><h1>공지사항</h1><p>다시마켓의 새로운 소식과 안전 거래 안내를 확인하세요.</p></div>
      </header>
      {announcements.isLoading ? <Loading /> : (
        <div className="announcement-list">
          {(announcements.data ?? []).map((item) => (
            <article key={item.id} className={item.pinned ? 'announcement pinned' : 'announcement'}>
              <button onClick={() => setOpen(open === item.id ? null : item.id)} aria-expanded={open === item.id}>
                <span className="notice-icon"><BellRing /></span>
                <span><small>{item.pinned ? '중요 공지' : shortDate(item.createdAt)}</small><strong>{item.title}</strong></span>
                <ChevronDown className={open === item.id ? 'rotated' : ''} />
              </button>
              {open === item.id && <div className="announcement-body">{item.content}</div>}
            </article>
          ))}
        </div>
      )}
    </div>
  )
}
