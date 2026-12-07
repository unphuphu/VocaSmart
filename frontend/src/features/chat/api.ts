import { apiRequest, ApiError, UNKNOWN_ERROR } from '@/lib/api/client'
import { postSse } from '@/lib/api/sse'

/**
 * Kiểu viết tay theo hợp đồng Task 49 (hội thoại) và kiến trúc mục 8.4 (SSE) vì backend Chat chưa có trong OpenAPI.
 * TODO: thay bằng kiểu sinh ra (`npm run gen:api`, `components['schemas']`) khi Task 49/50 merge.
 */
export interface ChatSuggestion {
  en: string
  vi: string
}

export type ChatRole = 'USER' | 'ASSISTANT'

export interface ChatMessage {
  id: string
  role: ChatRole
  content: string
  /** Rỗng với tin `USER`. */
  suggestions: ChatSuggestion[]
  createdAt: string
}

export interface ConversationSummary {
  id: string
  topicEn: string
  topicVi: string
  characterName: string
  messageCount: number
  createdAt: string
  updatedAt: string
}

export interface ConversationDetail extends ConversationSummary {
  messages: ChatMessage[]
}

export interface ConversationPage {
  items: ConversationSummary[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

/** Giới hạn của PRD 4.6: chủ đề ≤ 100 ký tự, tin nhắn ≤ 500 ký tự, hội thoại ≤ 100 tin. */
export const TOPIC_MAX_LENGTH = 100
export const MESSAGE_MAX_LENGTH = 500
export const CONVERSATION_MAX_MESSAGES = 100
export const CONVERSATION_PAGE_SIZE = 20

export function fetchSuggestedTopics(signal?: AbortSignal): Promise<{ items: ChatSuggestion[] }> {
  return apiRequest<{ items: ChatSuggestion[] }>('/chat/suggested-topics', { signal })
}

export function fetchConversations(page: number, signal?: AbortSignal): Promise<ConversationPage> {
  return apiRequest<ConversationPage>(`/conversations?page=${page}&size=${CONVERSATION_PAGE_SIZE}`, { signal })
}

export function fetchConversation(id: string, signal?: AbortSignal): Promise<ConversationDetail> {
  return apiRequest<ConversationDetail>(`/conversations/${encodeURIComponent(id)}`, { signal })
}

export function createConversation(topicInput: string): Promise<ConversationDetail> {
  return apiRequest<ConversationDetail>('/conversations', { method: 'POST', body: { topicInput } })
}

export function deleteConversation(id: string): Promise<void> {
  return apiRequest<void>(`/conversations/${encodeURIComponent(id)}`, { method: 'DELETE' })
}

/**
 * Sự kiện của `POST /conversations/{id}/messages` (kiến trúc 8.4).
 *
 * GIẢ ĐỊNH về `data` của từng event, cần Task 50 xác nhận (kiến trúc chưa chốt trường):
 * - `ready`: `{}`.
 * - `delta`: `{"text": "<đoạn chữ>"}`.
 * - `suggestions`: `{"suggestions": [{"en", "vi"}]}` (cũng nhận mảng trần).
 * - `done`: `{"userMessageId"?, "assistantMessageId"?, "remainingToday"?}`, mọi trường đều tùy chọn.
 * - `error`: `{"code": "AI_UNAVAILABLE", "message"?}`; `code` là mã ở kiến trúc mục 5.5.
 */
export type ChatStreamEvent =
  | { type: 'ready' }
  | { type: 'delta'; text: string }
  | { type: 'suggestions'; suggestions: ChatSuggestion[] }
  | { type: 'done'; remainingToday: number | null }
  | { type: 'error'; code: string }

/**
 * Gửi tin và trả các sự kiện theo thứ tự. Lỗi HTTP trước khi mở stream ném `ApiError`; event bất thường
 * (lạ, JSON hỏng) bị bỏ qua, riêng `error` hỏng vẫn thành `error` mã `UNKNOWN_ERROR` để người dùng thấy lỗi.
 */
export async function* sendChatMessage(
  conversationId: string,
  content: string,
  signal?: AbortSignal,
): AsyncGenerator<ChatStreamEvent> {
  const stream = postSse(`/conversations/${encodeURIComponent(conversationId)}/messages`, {
    body: { content },
    signal,
  })
  for await (const raw of stream) {
    const event = toChatEvent(raw.event, raw.data)
    if (event) yield event
  }
}

export function toChatEvent(name: string, data: string): ChatStreamEvent | null {
  const payload = parseJson(data)
  switch (name) {
    case 'ready':
      return { type: 'ready' }
    case 'delta': {
      const text = isRecord(payload) ? payload.text : undefined
      return typeof text === 'string' && text !== '' ? { type: 'delta', text } : null
    }
    case 'suggestions': {
      const list = Array.isArray(payload) ? payload : isRecord(payload) ? payload.suggestions : undefined
      return { type: 'suggestions', suggestions: toSuggestions(list) }
    }
    case 'done': {
      const remaining = isRecord(payload) ? payload.remainingToday : undefined
      return { type: 'done', remainingToday: typeof remaining === 'number' ? remaining : null }
    }
    case 'error': {
      const code = isRecord(payload) ? payload.code : undefined
      return { type: 'error', code: typeof code === 'string' ? code : UNKNOWN_ERROR }
    }
    default:
      return null
  }
}

/** Lỗi `event: error` giữa chừng dùng chung `ApiError` để màn hình chọn câu theo mã như lỗi HTTP. */
export function streamError(code: string): ApiError {
  return new ApiError(200, code)
}

function toSuggestions(list: unknown): ChatSuggestion[] {
  if (!Array.isArray(list)) return []
  return list.flatMap((item) =>
    isRecord(item) && typeof item.en === 'string' && item.en !== ''
      ? [{ en: item.en, vi: typeof item.vi === 'string' ? item.vi : '' }]
      : [],
  )
}

function parseJson(data: string): unknown {
  try {
    return JSON.parse(data)
  } catch {
    return undefined
  }
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}
