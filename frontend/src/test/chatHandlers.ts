import { http, HttpResponse } from 'msw'

import type {
  ChatCorrection,
  ChatMessage,
  ChatSuggestion,
  ConversationDetail,
  ConversationPage,
  ConversationSummary,
} from '@/features/chat/api'
import { ME, problem } from '@/test/authHandlers'

/** `GET /auth/me` có cờ Chat bật. */
export function chatEnabledMe() {
  return http.get('/api/v1/auth/me', () => HttpResponse.json({ ...ME, features: { ...ME.features, chat: true } }))
}

export const TOPICS: ChatSuggestion[] = [
  { en: 'Ordering coffee at a cafe', vi: 'Đặt đồ uống tại quán cà phê' },
  { en: 'Job interview for a marketing role', vi: 'Phỏng vấn xin việc vị trí Marketing' },
  { en: 'Checking in at an airport hotel', vi: 'Làm thủ tục nhận phòng khách sạn' },
]

export const REPLY_SUGGESTIONS: ChatSuggestion[] = [
  { en: 'Medium size, for here please.', vi: 'Cỡ vừa, uống tại quán giúp mình nhé.' },
  { en: 'Could I also add a croissant, please?', vi: 'Cho mình gọi thêm một bánh sừng bò nữa nhé?' },
  { en: 'How much is that in total?', vi: 'Tổng cộng là bao nhiêu vậy?' },
]

let counter = 0
const nextId = (prefix: string) => `${prefix}-${(counter += 1)}`

export function message(overrides: Partial<ChatMessage> & Pick<ChatMessage, 'role' | 'content'>): ChatMessage {
  return {
    id: nextId('msg'),
    suggestions: [],
    createdAt: '2026-12-05T08:00:00Z',
    ...overrides,
  }
}

export function conversation(overrides: Partial<ConversationDetail> = {}): ConversationDetail {
  const messages = overrides.messages ?? [
    message({ role: 'ASSISTANT', content: 'Hi! What can I get for you today?', suggestions: REPLY_SUGGESTIONS }),
  ]
  return {
    id: nextId('conv'),
    topicEn: 'Ordering coffee at a cafe',
    topicVi: 'Đặt đồ uống tại quán cà phê',
    characterName: 'Barista tại quán cà phê',
    createdAt: '2026-12-05T08:00:00Z',
    updatedAt: '2026-12-05T08:00:00Z',
    ...overrides,
    messages,
    messageCount: overrides.messageCount ?? messages.length,
  }
}

function summary({ messages: _messages, ...rest }: ConversationDetail): ConversationSummary {
  return rest
}

const encoder = new TextEncoder()

/**
 * Một khung SSE như Spring `SseEmitter` thật ghi (đã quan sát bằng `curl -N`, Task 52): `event:` và `data:` KHÔNG có
 * dấu cách sau dấu hai chấm, kết thúc bằng dòng trống.
 */
export function sseEvent(event: string, data: unknown = {}): string {
  return `event:${event}\ndata:${JSON.stringify(data)}\n\n`
}

export function sseResponse(frames: string[]): Response {
  const stream = new ReadableStream<Uint8Array>({
    start(controller) {
      for (const frame of frames) controller.enqueue(encoder.encode(frame))
      controller.close()
    },
  })
  return new HttpResponse(stream, { headers: { 'Content-Type': 'text/event-stream' } })
}

/** Stream do test điều khiển: đẩy từng khung khi muốn, để kiểm tra chữ hiện dần. */
export function controlledSse() {
  let controller!: ReadableStreamDefaultController<Uint8Array>
  const stream = new ReadableStream<Uint8Array>({
    start(c) {
      controller = c
    },
  })
  return {
    response: () => new HttpResponse(stream, { headers: { 'Content-Type': 'text/event-stream' } }),
    push: (frame: string) => controller.enqueue(encoder.encode(frame)),
    close: () => controller.close(),
  }
}

export interface SentMessage {
  conversationId: string
  content: string
}

/**
 * Backend giả của Chat (Task 49 + hợp đồng SSE giả định cho Task 50). Trạng thái hội thoại nằm trong bộ nhớ:
 * gửi tin thành công thì lưu cặp tin USER + ASSISTANT để lần tải lại thấy đúng như backend thật.
 * `send` quyết định phản hồi của `POST /conversations/{id}/messages`; mặc định trả câu "Sure!" + gợi ý.
 */
export function chatHandlers({
  conversations: initial = [],
  topics = TOPICS,
  created,
  failCreateWith,
  send,
}: {
  conversations?: ConversationDetail[]
  topics?: ChatSuggestion[]
  created?: ConversationDetail
  failCreateWith?: { status: number; code: string }
  /** Tự dựng phản hồi SSE hoặc lỗi; muốn lưu tin như thành công thì gọi `persist` trả về từ `chatHandlers`. */
  send?: (info: SentMessage & { attempt: number }) => Response | Promise<Response>
} = {}) {
  const store = new Map(initial.map((item) => [item.id, item]))
  const sent: SentMessage[] = []
  const created_: string[] = []
  const deleted: string[] = []
  const pages: number[] = []

  /** Lưu cặp tin USER + ASSISTANT như backend thật làm khi stream hoàn tất (gọi trước khi gửi `done`). */
  const persist = (
    conversationId: string,
    content: string,
    reply: string,
    suggestions: ChatSuggestion[] = [],
    correction: ChatCorrection | null = null,
  ) => {
    const target = store.get(conversationId)
    if (!target) return
    target.messages.push(
      message({ role: 'USER', content, correction }),
      message({ role: 'ASSISTANT', content: reply, suggestions }),
    )
    target.messageCount = target.messages.length
  }

  const defaultSend = ({ conversationId, content }: SentMessage) => {
    persist(conversationId, content, `Sure! You said: ${content}`, REPLY_SUGGESTIONS)
    return sseResponse([
      sseEvent('ready'),
      sseEvent('delta', { text: 'Sure! ' }),
      sseEvent('delta', { text: `You said: ${content}` }),
      sseEvent('suggestions', { suggestions: REPLY_SUGGESTIONS }),
      sseEvent('done', { remainingToday: 98 }),
    ])
  }

  const handlers = [
    http.get('/api/v1/chat/suggested-topics', () => HttpResponse.json({ items: topics })),
    http.get('/api/v1/conversations', ({ request }) => {
      const url = new URL(request.url)
      const page = Number(url.searchParams.get('page') ?? 0)
      const size = Number(url.searchParams.get('size') ?? 20)
      pages.push(page)
      const all = [...store.values()].map(summary)
      const body: ConversationPage = {
        items: all.slice(page * size, page * size + size),
        page,
        size,
        totalItems: all.length,
        totalPages: Math.ceil(all.length / size),
      }
      return HttpResponse.json(body)
    }),
    http.get('/api/v1/conversations/:id', ({ params }) => {
      const found = store.get(String(params.id))
      return found ? HttpResponse.json(found) : problem(404, 'NOT_FOUND')
    }),
    http.post('/api/v1/conversations', async ({ request }) => {
      const body = (await request.json()) as { topicInput: string }
      created_.push(body.topicInput)
      if (failCreateWith) return problem(failCreateWith.status, failCreateWith.code)
      const detail = created ?? conversation({ topicEn: body.topicInput })
      store.set(detail.id, detail)
      return HttpResponse.json(detail, { status: 201 })
    }),
    http.delete('/api/v1/conversations/:id', ({ params }) => {
      const id = String(params.id)
      if (!store.delete(id)) return problem(404, 'NOT_FOUND')
      deleted.push(id)
      return new HttpResponse(null, { status: 204 })
    }),
    http.post('/api/v1/conversations/:id/messages', async ({ request, params }) => {
      const conversationId = String(params.id)
      const { content } = (await request.json()) as { content: string }
      const info = { conversationId, content }
      sent.push(info)
      return (send ?? defaultSend)({ ...info, attempt: sent.length })
    }),
  ]

  return { handlers, store, sent, created: created_, deleted, pages, persist }
}
