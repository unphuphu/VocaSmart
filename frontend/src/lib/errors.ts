import { ApiError, NETWORK_ERROR, UNKNOWN_ERROR } from '@/lib/api/client'

/**
 * Câu tiếng Việt cho từng mã lỗi của backend (kiến trúc mục 5.5). Màn hình có thể ghi đè bằng câu riêng
 * trong messages.ts của feature khi cần ngữ cảnh cụ thể hơn.
 */
const MESSAGES: Record<string, string> = {
  VALIDATION_ERROR: 'Dữ liệu chưa hợp lệ, vui lòng kiểm tra lại.',
  UNAUTHENTICATED: 'Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.',
  INVALID_CREDENTIALS: 'Tên đăng nhập hoặc mật khẩu không đúng.',
  INVITE_CODE_INVALID: 'Mã mời không đúng.',
  CSRF_INVALID: 'Phiên làm việc đã thay đổi, vui lòng thử lại.',
  GRAMMAR_READONLY: 'Không thể sửa hoặc xóa thì có sẵn của hệ thống.',
  NOT_FOUND: 'Không tìm thấy nội dung này.',
  USERNAME_TAKEN: 'Tên đăng nhập này đã có người dùng.',
  CATEGORY_NAME_DUPLICATED: 'Bạn đã có danh mục trùng tên.',
  WORD_DUPLICATED: 'Từ này đã có trong danh mục.',
  IMPORT_INVALID: 'File bài học không hợp lệ, hãy bấm Kiểm tra để xem lỗi.',
  ITEM_ALREADY_ANSWERED: 'Câu này đã được trả lời.',
  LIMIT_EXCEEDED: 'Bạn đã đạt giới hạn cho phép.',
  CONVERSATION_FULL: 'Hội thoại đã dài, hãy bắt đầu hội thoại mới.',
  TOO_MANY_ATTEMPTS: 'Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau 15 phút.',
  AI_QUOTA_EXCEEDED: 'Bạn đã dùng hết lượt hôm nay. Hãy quay lại vào ngày mai.',
  AI_UNAVAILABLE: 'Dịch vụ AI đang gặp sự cố, vui lòng thử lại.',
  AI_DISABLED: 'Tính năng AI đang tạm ngưng.',
  [NETWORK_ERROR]: 'Không kết nối được máy chủ. Vui lòng kiểm tra mạng và thử lại.',
  [UNKNOWN_ERROR]: 'Đã có lỗi xảy ra, vui lòng thử lại.',
}

export function messageForCode(code: string): string {
  return MESSAGES[code] ?? MESSAGES[UNKNOWN_ERROR]!
}

/** Câu cho lỗi bị khóa tạm, nói đúng số phút còn phải chờ theo `Retry-After` (làm tròn lên). */
export function tooManyAttemptsMessage(retryAfterSeconds: number): string {
  const minutes = Math.max(1, Math.ceil(retryAfterSeconds / 60))
  return `Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau ${minutes} phút.`
}

export function errorMessage(error: unknown): string {
  if (!(error instanceof ApiError)) {
    return messageForCode(UNKNOWN_ERROR)
  }
  if (error.code === 'TOO_MANY_ATTEMPTS' && error.retryAfterSeconds !== undefined) {
    return tooManyAttemptsMessage(error.retryAfterSeconds)
  }
  return messageForCode(error.code)
}
