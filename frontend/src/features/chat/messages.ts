import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'

const ERRORS: Record<string, string> = {
  AI_QUOTA_EXCEEDED: 'Bạn đã dùng hết lượt hôm nay, quay lại vào ngày mai',
  AI_CAPACITY_EXHAUSTED: 'Tạm hết lượt, quay lại sau',
  AI_UNAVAILABLE: 'Dịch vụ AI đang gặp sự cố, vui lòng thử lại.',
  AI_DISABLED: 'Tính năng AI đang tạm ngưng.',
  CONVERSATION_FULL: 'Hội thoại đã dài, hãy bắt đầu hội thoại mới',
}

/** Chữ của màn Chat AI (theo chat-start.html, chat-conversation.html; thêm lịch sử theo kiến trúc 9.8 #7). */
export const chatMessages = {
  title: 'Chat AI',
  subtitle: 'Luyện hội thoại tiếng Anh theo chủ đề, AI đóng vai nhân vật trò chuyện cùng bạn',
  assistantName: 'Trợ lý hội thoại AI',
  // Màn bắt đầu
  startSubtitle: 'Sẵn sàng đóng vai theo chủ đề bạn chọn',
  startPrompt: 'Hãy yêu cầu một chủ đề hội thoại.',
  startHint:
    'Ví dụ: Quán cà phê, Phỏng vấn xin việc, Du lịch sân bay hoặc Thảo luận công việc. Tôi sẽ đóng vai nhân vật và trò chuyện tiếng Anh cùng bạn.',
  topicInputLabel: 'Chủ đề hội thoại',
  topicPlaceholder: 'Nhập chủ đề hội thoại bằng tiếng Việt hoặc tiếng Anh...',
  topicStart: 'Bắt đầu',
  topicStarting: 'Đang tạo hội thoại…',
  suggestedTopics: 'Chủ đề gợi ý',
  suggestedTopicsHint: 'Nhấn vào một chủ đề để bắt đầu ngay',
  suggestedTopicsLoading: 'Đang tải chủ đề gợi ý…',
  suggestedTopicsError: 'Chưa tải được chủ đề gợi ý, bạn vẫn có thể tự nhập chủ đề.',
    // Lịch sử
  historyTitle: 'Lịch sử hội thoại',
  historyPagination: 'Phân trang lịch sử hội thoại',
  historyLoading: 'Đang tải lịch sử hội thoại…',
  historyEmptyTitle: 'Chưa có hội thoại nào',
  historyEmptyDescription: 'Chọn một chủ đề gợi ý hoặc tự nhập chủ đề để bắt đầu hội thoại đầu tiên.',
  historyItem: (topicEn: string, characterName: string) => `${topicEn} với ${characterName}`,
  historyMeta: (characterName: string, messageCount: number) => `${characterName} • ${messageCount} tin nhắn`,
  openConversation: (topicEn: string) => `Mở hội thoại ${topicEn}`,
  delete: (topicEn: string) => `Xóa hội thoại ${topicEn}`,
  deleteTitle: 'Xóa hội thoại này?',
  deleteDescription: (topicEn: string) =>
    `Hội thoại "${topicEn}" và toàn bộ tin nhắn sẽ bị xóa vĩnh viễn, không thể khôi phục.`,
  deleteConfirm: 'Xóa hội thoại',
  deleteFailed: 'Không xóa được hội thoại, vui lòng thử lại.',
  // Màn hội thoại
  newConversation: 'Hội thoại mới',
  character: (name: string, topicEn: string) => `Nhân vật: ${name} • Chủ đề: ${topicEn}`,
  loadingConversation: 'Đang tải hội thoại…',
  notFoundBack: 'Quay lại Chat AI',
  messagesLabel: 'Tin nhắn hội thoại',
  you: 'Bạn',
  assistantReplying: 'Trợ lý đang trả lời…',
  assistantReplyingStatus: 'Trợ lý đang trả lời',
  unsent: 'Chưa gửi được',
  messageInputLabel: 'Tin nhắn tiếng Anh của bạn',
  messagePlaceholder: 'Nhập câu tiếng Anh của bạn...',
  send: 'Gửi',
  sending: 'Đang gửi…',
  resend: 'Gửi lại',
  correctionTitle: 'Sửa lỗi câu',
  hint: 'Gợi ý',
  hintTitle: 'Gợi ý câu tiếng Anh để chat tiếp',
  hintDescription: 'Nhấn vào câu để điền vào khung chat, bạn vẫn cần bấm Gửi',
  hintNone: 'Chưa có gợi ý cho lượt này.',
  // Tên truy cập phải chứa chữ nhìn thấy (en rồi vi) theo WCAG 2.5.3 (axe label-content-name-mismatch).
  useSuggestion: (en: string, vi: string) => `Điền câu gợi ý vào khung chat: ${en} ${vi}`.trim(),
  remaining: (count: number) => `Hôm nay còn ${count} lượt chat`,
  full: 'Hội thoại đã dài, hãy bắt đầu hội thoại mới',
  privacy:
    'Nội dung bạn nhập được gửi tới dịch vụ AI bên thứ ba và có thể được dùng để cải thiện dịch vụ đó. Đừng nhập thông tin cá nhân.',
  counterLabel: (length: number, max: number) => `Đã nhập ${length} trên tối đa ${max} ký tự`,
}

/** Câu lỗi cho Chat (kiến trúc mục 5.5); mã khác dùng câu chung của `lib/errors`. */
export function chatErrorMessage(error: unknown): string {
  if (error instanceof ApiError && ERRORS[error.code]) return ERRORS[error.code]!
  return errorMessage(error)
}

/** Hết lượt, AI tắt hoặc hội thoại đầy thì gửi lại ngay không có ích: không hiện nút *Gửi lại*. */
export function isRetryable(error: unknown): boolean {
  return !(
    error instanceof ApiError &&
    ['AI_QUOTA_EXCEEDED', 'AI_CAPACITY_EXHAUSTED', 'AI_DISABLED', 'CONVERSATION_FULL'].includes(error.code)
  )
}

export function isConversationFull(error: unknown): boolean {
  return error instanceof ApiError && error.code === 'CONVERSATION_FULL'
}
