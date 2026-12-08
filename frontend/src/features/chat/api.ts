import { apiRequest, ApiError, UNKNOWN_ERROR } from '@/lib/api/client'
import type { components } from '@/lib/api/schema'
import { postSse } from '@/lib/api/sse'

type Schemas = components['schemas']

/** Kiểu sinh từ OpenAPI (`npm run gen:api`); backend luôn trả đủ trường nên ép lại cho chặt. */
export type ChatSuggestion = Required<Schemas['SuggestionResponse']>
/** Lời sửa câu của người học (Q57): câu đã sửa và giải thích tiếng Việt (có thể rỗng). */
export type ChatCorrection = Required<Schemas['CorrectionResponse']>
export type ChatMessage = Omit<Required<Schemas['ChatMessageResponse']>, 'correction'> & {
  /** Rỗng với tin `USER`. */
  suggestions: ChatSuggestion[]
  /** Chỉ có ở tin `USER` có lỗi; `null`/không có khi câu đúng và với tin `ASSISTANT`. */
  correction?: ChatCorrection | null
}
export type ChatRole = ChatMessage['role']
export type SuggestedTopics = { items: ChatSuggestion[] }
export type ConversationSummary = Required<Schemas['ConversationSummary']>
export type ConversationDetail = Required<Omit<Schemas['ConversationDetail'], 'messages'>> & {
  messages: ChatMessage[]
}
export type ConversationPage = Omit<Required<Schemas['ConversationPage']>, 'items'> & {
  items: ConversationSummary[]
}

/** Giới hạn của PRD 4.6: chủ đề ≤ 100 ký tự, tin nhắn ≤ 500 ký tự, hội thoại ≤ 100 tin. */
export const TOPIC_MAX_LENGTH = 100
export const MESSAGE_MAX_LENGTH = 500
export const CONVERSATION_MAX_MESSAGES = 100
export const CONVERSATION_PAGE_SIZE = 20

export function fetchSuggestedTopics(signal?: AbortSignal): Promise<SuggestedTopics> {
  return apiRequest<SuggestedTopics>('/chat/suggested-topics', { signal })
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
 * Sự kiện của `POST /conversations/{id}/messages` (kiến trúc 8.4). Kiểu viết tay vì OpenAPI không mô tả stream.
 * Dạng `data` đã đối chiếu với luồng thật của backend (Task 50, quan sát bằng `curl -N`; Spring ghi
 * `event:ready` và `data:{...}` KHÔNG có dấu cách sau dấu hai chấm, `parseSseStream` đã xử lý):
 * - `ready`: `{}`.
 * - `delta`: `{"text": "<đoạn chữ>"}`.
 * - `correction`: `{"correction": {"corrected", "explanation"}}`, chỉ khi câu người học có lỗi, trước `suggestions` (Q57).
 * - `suggestions`: `{"suggestions": [{"en", "vi"}]}` (parser cũng nhận mảng trần).
 * - `done`: `{"remainingToday": <số>}`; `error`: `{"code": "<mã ở kiến trúc 5.5>", "message"?}`.
 */
export type ChatStreamEvent =
  | { type: 'ready' }
  | { type: 'delta'; text: string }
  | { type: 'correction'; correction: ChatCorrection }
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
    case 'correction': {
      const correction = toCorrection(isRecord(payload) ? payload.correction : undefined)
      return correction ? { type: 'correction', correction } : null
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

export function toCorrection(value: unknown): ChatCorrection | null {
  if (!isRecord(value) || typeof value.corrected !== 'string' || value.corrected.trim() === '') return null
  return {
    corrected: value.corrected,
    explanation: typeof value.explanation === 'string' ? value.explanation : '',
  }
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
