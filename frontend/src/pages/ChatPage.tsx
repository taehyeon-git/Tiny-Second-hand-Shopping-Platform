import { Client } from '@stomp/stompjs'
import SockJS from 'sockjs-client'
import { Flag, MessageCircle, MoreHorizontal, Package, Send, UserRound } from 'lucide-react'
import { FormEvent, useEffect, useMemo } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { EmptyState } from '../components/EmptyState'
import { Loading } from '../components/Loading'
import { api, ensureCsrf, errorMessage } from '../lib/api'
import { dateTime } from '../lib/format'
import { useAuth } from '../store/auth'
import type { ChatMessage, ChatRoom, Page } from '../types'

export function ChatPage() {
  const { roomId } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const user = useAuth((state) => state.user)!
  const rooms = useQuery({
    queryKey: ['chat-rooms'],
    queryFn: () => api.get<ChatRoom[]>('/chat/rooms').then((r) => r.data),
  })
  const selectedRoom = rooms.data?.find((room) => room.id === Number(roomId))
  const messages = useQuery({
    queryKey: ['chat-messages', roomId],
    queryFn: () => api.get<Page<ChatMessage>>(`/chat/rooms/${roomId}/messages`).then((r) => r.data),
    enabled: Boolean(roomId),
    refetchInterval: 20_000,
  })

  useEffect(() => {
    if (!roomId) return
    const client = new Client({
      webSocketFactory: () => new SockJS('/ws') as unknown as WebSocket,
      reconnectDelay: 3000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      onConnect: () => {
        client.subscribe(`/topic/chat/${roomId}`, () => {
          void queryClient.invalidateQueries({ queryKey: ['chat-messages', roomId] })
          void queryClient.invalidateQueries({ queryKey: ['chat-rooms'] })
        })
      },
    })
    client.activate()
    return () => { void client.deactivate() }
  }, [queryClient, roomId])

  const send = useMutation({
    mutationFn: async (content: string) => {
      await ensureCsrf()
      return api.post<ChatMessage>(`/chat/rooms/${roomId}/messages`, { content })
    },
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['chat-messages', roomId] })
      void queryClient.invalidateQueries({ queryKey: ['chat-rooms'] })
    },
  })

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const content = String(form.get('content') || '').trim()
    if (!content) return
    send.mutate(content)
    event.currentTarget.reset()
  }

  const orderedMessages = useMemo(
    () => [...(messages.data?.content ?? [])].reverse(),
    [messages.data?.content],
  )

  return (
    <div className="chat-page">
      <aside className={roomId ? 'chat-sidebar mobile-hidden' : 'chat-sidebar'}>
        <header><div><p className="eyebrow">MESSAGES</p><h1>채팅</h1></div><MessageCircle /></header>
        {rooms.isLoading ? <Loading /> : rooms.data?.length ? (
          <div className="room-list">{rooms.data.map((room) => (
            <button className={room.id === Number(roomId) ? 'active' : ''} key={room.id} onClick={() => navigate(`/chat/${room.id}`)}>
              {room.productThumbnail ? <img src={room.productThumbnail} alt="" /> : <span className="mini-placeholder"><Package /></span>}
              <span><strong>{room.otherNickname}</strong><small>{room.productTitle}</small></span>
              <time>{dateTime(room.lastMessageAt)}</time>
              {room.unreadCount > 0 && <b className="unread-badge" aria-label={`읽지 않음 ${room.unreadCount}개`}>{Math.min(room.unreadCount, 99)}</b>}
            </button>
          ))}</div>
        ) : <EmptyState icon={MessageCircle} title="아직 시작한 채팅이 없어요" description="상품 상세에서 판매자에게 궁금한 점을 물어보세요." />}
      </aside>

      <section className="chat-conversation">
        {!selectedRoom ? (
          <div className="conversation-empty"><MessageCircle /><h2>대화를 선택해 주세요</h2><p>거래 과정과 약속은 채팅에 남겨두는 것이 안전해요.</p></div>
        ) : (
          <>
            <header className="conversation-header">
              <button className="mobile-back" onClick={() => navigate('/chat')}>‹</button>
              <span className="avatar"><UserRound /></span>
              <div><strong>{selectedRoom.otherNickname}</strong><Link to={`/products/${selectedRoom.productId}`}>{selectedRoom.productTitle}</Link></div>
              <button className="icon-button" aria-label="채팅 메뉴"><MoreHorizontal /></button>
            </header>
            <div className="conversation-safety"><span>안전 안내</span> 외부 송금이나 메신저 이동을 유도하면 대화를 멈추고 신고해 주세요.</div>
            <div className="message-list" aria-live="polite">
              {messages.isLoading ? <Loading /> : orderedMessages.map((message) => {
                const mine = message.senderId === user.id
                const system = message.type === 'SYSTEM'
                if (system) return <div className="system-message" key={message.id}>{message.content}</div>
                return (
                  <div className={mine ? 'message mine' : 'message'} key={message.id}>
                    {!mine && <span className="mini-avatar">{message.senderNickname[0]}</span>}
                    <div><small>{!mine && message.senderNickname}</small><p>{message.content}</p><time>{dateTime(message.createdAt)}</time></div>
                    {!mine && <button className="message-report" title="메시지 신고" onClick={() => void reportMessage(message.id)}><Flag /></button>}
                  </div>
                )
              })}
            </div>
            <form className="message-composer" onSubmit={submit}>
              <textarea name="content" maxLength={2000} placeholder="메시지를 입력하세요" aria-label="메시지" required />
              <button className="button primary" disabled={send.isPending}><Send /> 전송</button>
            </form>
            {send.isError && <div className="composer-error">{errorMessage(send.error)}</div>}
          </>
        )}
      </section>
    </div>
  )
}

async function reportMessage(messageId: number) {
  const reason = window.prompt('신고 사유를 10자 이상 적어 주세요.')
  if (!reason || reason.trim().length < 10) return
  try {
    await ensureCsrf()
    await api.post('/reports', {
      targetType: 'MESSAGE',
      targetId: messageId,
      reportType: 'ABUSE',
      reason,
    })
    window.alert('신고가 접수되었습니다.')
  } catch (error) {
    window.alert(errorMessage(error))
  }
}
