import type { TranslationDirection } from '@/features/translation/api'
import { ApiError } from '@/lib/api/client'
import { errorMessage } from '@/lib/errors'

const LANGUAGE: Record<TranslationDirection, { source: string; target: string }> = {
  EN_VI: { source: 'Tiếng Anh', target: 'Tiếng Việt' },
  VI_EN: { source: 'Tiếng Việt', target: 'Tiếng Anh' },
}

const ERRORS: Record<string, string> = {
  AI_QUOTA_EXCEEDED: 'Bạn đã dùng hết lượt hôm nay, quay lại vào ngày mai',
  AI_CAPACITY_EXHAUSTED: 'Tạm hết lượt, quay lại sau',
  AI_UNAVAILABLE: 'Dịch vụ AI đang gặp sự cố, vui lòng thử lại.',
  AI_DISABLED: 'Tính năng AI đang tạm ngưng.',
}

/** Chữ của màn Dịch (theo translation.html; phụ đề sửa cho khớp tính năng thật, kiến trúc 9.8 #6). */
export const translationMessages = {
  title: 'Dịch tiếng Anh',
  subtitle: 'Dịch hai chiều Anh – Việt và lưu từ vựng nổi bật vào danh mục',
  directionGroup: 'Chiều dịch',
  swap: 'Đảo chiều ngôn ngữ',
  sourceLanguage: (direction: TranslationDirection) => LANGUAGE[direction].source,
  targetLanguage: (direction: TranslationDirection) => LANGUAGE[direction].target,
  sourceHeading: (direction: TranslationDirection) => `Văn bản gốc (${LANGUAGE[direction].source})`,
  targetHeading: (direction: TranslationDirection) => `Bản dịch (${LANGUAGE[direction].target})`,
  placeholder: 'Nhập từ, câu hoặc đoạn văn cần dịch...',
  clear: 'Xóa văn bản',
  counter: (length: number, max: number) => `${length} / ${max}`,
  counterLabel: (length: number, max: number) => `Đã nhập ${length} trên tối đa ${max} ký tự`,
  listen: 'Nghe phát âm',
  stopListening: 'Dừng nghe',
  listenUnsupported: 'Trình duyệt này chưa hỗ trợ đọc to.',
  translate: 'Dịch ngay',
  translating: 'Đang dịch…',
  privacy:
    'Nội dung bạn nhập được gửi tới dịch vụ AI bên thứ ba và có thể được dùng để cải thiện dịch vụ đó. Đừng nhập thông tin cá nhân.',
  emptyResult: 'Nhập văn bản bên trái và nhấn "Dịch ngay" để xem kết quả.',
  copy: 'Sao chép',
  copied: 'Đã sao chép',
  copyFailed: 'Không sao chép được',
  highlightsTitle: 'Từ vựng nổi bật trong câu',
  highlightsEmpty: 'Chưa có từ vựng nổi bật cho bản dịch này.',
  highlight: (term: string, meaning: string) => `${term}: ${meaning}`,
  save: 'Lưu vào danh mục',
  // Bắt đầu bằng chữ nhìn thấy "Lưu vào danh mục" (WCAG 2.5.3).
  saveWord: (term: string) => `Lưu vào danh mục: ${term}`,
  remaining: (count: number) => `Hôm nay còn ${count} lượt dịch`,
  retry: 'Thử lại',
}

/** Câu lỗi cho kết quả dịch (kiến trúc mục 5.5); mã khác dùng câu chung của `lib/errors`. */
export function translateErrorMessage(error: unknown): string {
  if (error instanceof ApiError && ERRORS[error.code]) return ERRORS[error.code]!
  return errorMessage(error)
}

/** Hết lượt hoặc AI bị tắt thì thử lại ngay không có ích: không hiện nút *Thử lại*. */
export function isRetryable(error: unknown): boolean {
  return !(
    error instanceof ApiError && ['AI_QUOTA_EXCEEDED', 'AI_CAPACITY_EXHAUSTED', 'AI_DISABLED'].includes(error.code)
  )
}
