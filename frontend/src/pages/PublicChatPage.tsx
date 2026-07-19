import { Client } from '@stomp/stompjs'
import SockJS from 'sockjs-client'
import { Globe2, Hash, Lock, MapPinned, MessageCircle, Send, ShieldAlert } from 'lucide-react'
import { FormEvent, useEffect } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useNavigate, useParams } from 'react-router-dom'
import { Loading } from '../components/Loading'
import { api, ensureCsrf, errorMessage } from '../lib/api'
import { dateTime } from '../lib/format'
import { useAuth } from '../store/auth'
import type { ChatMessage, Page } from '../types'

interface Channel {
  id: number
  type: string
  referenceKey?: string
  name: string
  locked: boolean
  member: boolean
}

export function PublicChatPage() {
  const { channelId } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const user = useAuth((state) => state.user)!
  const channels = useQuery({
    queryKey: ['public-channels'],
    queryFn: () => api.get<Channel[]>('/public-chat/channels').then((r) => r.data),
  })
  const selected = channels.data?.find((channel) => channel.id === Number(channelId))
  const messages = useQuery({
    queryKey: ['public-messages', channelId],
    queryFn: () => api.get<Page<ChatMessage>>(`/public-chat/channels/${channelId}/messages`).then((r) => r.data),
    enabled: Boolean(channelId) && Boolean(selected?.member),
  })

  useEffect(() => {
    if (!channelId) return
    const client = new Client({
      webSocketFactory: () => new SockJS('/ws') as unknown as WebSocket,
      reconnectDelay: 3000,
      onConnect: () => client.subscribe(`/topic/public-chat/${channelId}`, () =>
        void queryClient.invalidateQueries({ queryKey: ['public-messages', channelId] })),
    })
    client.activate()
    return () => { void client.deactivate() }
  }, [channelId, queryClient])

  const send = useMutation({
    mutationFn: async (content: string) => {
      await ensureCsrf()
      return api.post(`/public-chat/channels/${channelId}/messages`, { content })
    },
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['public-messages', channelId] }),
  })
  const membership = useMutation({
    mutationFn: async (join: boolean) => {
      await ensureCsrf()
      if (join) return api.post(`/public-chat/channels/${channelId}/members`)
      return api.delete(`/public-chat/channels/${channelId}/members/me`)
    },
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['public-channels'] })
      await queryClient.invalidateQueries({ queryKey: ['public-messages', channelId] })
    },
  })

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const content = String(new FormData(event.currentTarget).get('content') || '').trim()
    if (!content) return
    send.mutate(content)
    event.currentTarget.reset()
  }

  async function reportMessage(messageId: number) {
    const reason = window.prompt('신고 사유를 10자 이상 적어 주세요.')
    if (!reason || reason.trim().length < 10) return
    try {
      await ensureCsrf()
      await api.post('/reports', {
        targetType: 'PUBLIC_MESSAGE',
        targetId: messageId,
        reportType: 'ABUSE',
        reason,
      })
      window.alert('신고가 접수되었습니다.')
    } catch (error) {
      window.alert(errorMessage(error))
    }
  }

  return (
    <div className="page-container public-chat-page">
      <header className="page-heading"><p className="eyebrow">NEIGHBORHOOD</p><div><h1>동네 이야기</h1><p>지역과 관심사가 같은 이웃과 가볍게 이야기해 보세요.</p></div></header>
      <div className="public-chat-layout">
        <aside>
          <h2>채널</h2>
          {(channels.data ?? []).map((channel) => (
            <button className={channel.id === Number(channelId) ? 'active' : ''} key={channel.id} onClick={() => navigate(`/public-chat/${channel.id}`)}>
              <span>{channel.type === 'GLOBAL' ? <Globe2 /> : channel.type === 'REGION' ? <MapPinned /> : <Hash />}</span>
              <p><strong>{channel.name}</strong><small>{channel.type === 'GLOBAL' ? '모든 이웃' : channel.type === 'REGION' ? '지역 채널' : '관심사 채널'}</small></p>
              {channel.locked && <Lock />}
            </button>
          ))}
        </aside>
        <section>
          {!selected ? <div className="conversation-empty"><MessageCircle /><h2>참여할 채널을 선택하세요</h2><p>개인정보와 외부 연락처는 공개 채팅에 올리지 마세요.</p></div> : !selected.member ? (
            <div className="conversation-empty"><MessageCircle /><h2>{selected.name}에 참여할까요?</h2><p>참여 후 메시지를 읽고 보낼 수 있으며 언제든 나갈 수 있습니다.</p><button className="button primary" onClick={() => membership.mutate(true)}>채널 참여</button></div>
          ) : (
            <>
              <header><div><span>#</span><p><strong>{selected.name}</strong><small>도배와 금칙어는 자동으로 제한됩니다.</small></p></div><button className="text-button" onClick={() => membership.mutate(false)}>채널 나가기</button>{selected.locked && <b><Lock /> 관리자 잠금</b>}</header>
              <div className="public-message-list">
                {messages.isLoading ? <Loading /> : [...(messages.data?.content ?? [])].reverse().map((message) => (
                  <article key={message.id}>
                    <span className="mini-avatar">{message.senderNickname[0]}</span>
                    <div><p><strong>{message.senderNickname}</strong><time>{dateTime(message.createdAt)}</time></p><span>{message.content}</span></div>
                    {message.senderId !== user.id && <button className="message-report" aria-label="메시지 신고" onClick={() => reportMessage(message.id)}><ShieldAlert /></button>}
                  </article>
                ))}
              </div>
              <form className="message-composer" onSubmit={submit}>
                <input name="content" maxLength={1000} placeholder={selected.locked ? '현재 채널은 잠겨 있습니다.' : `${user.nickname}(으)로 메시지 보내기`} disabled={selected.locked} required />
                <button className="button primary" disabled={selected.locked || send.isPending}><Send /> 전송</button>
              </form>
              {send.isError && <p className="composer-error">{errorMessage(send.error)}</p>}
            </>
          )}
        </section>
      </div>
    </div>
  )
}
