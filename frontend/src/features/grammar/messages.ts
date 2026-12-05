import type { GrammarKind, GrammarStatus } from '@/features/grammar/api'

/** Chữ của màn Ngữ pháp (theo grammar-list.html, grammar-detail.html; nhãn trạng thái theo PRD 4.5). */
export const grammarMessages = {
  status: {
    NOT_STARTED: 'Chưa học',
    REVIEWING: 'Đang ôn',
    LEARNED: 'Đã học',
  } satisfies Record<GrammarStatus, string>,
  kind: {
    TENSE: 'Các thì tiếng Anh',
    CUSTOM: 'Các cấu trúc ngữ pháp',
  } satisfies Record<GrammarKind, string>,
  quoted: (text: string) => `"${text}"`,
  list: {
    title: 'Ngữ pháp tiếng Anh',
    subtitle: 'Hệ thống hóa 12 thì tiếng Anh và các cấu trúc ngữ pháp thông dụng',
    tabsLabel: 'Chuyên mục ngữ pháp',
    tab: (label: string, count: number | undefined) => (count === undefined ? label : `${label} (${count})`),
    create: 'Thêm cấu trúc ngữ pháp',
    loading: 'Đang tải ngữ pháp…',
    searchLabel: 'Tìm thì hoặc cấu trúc ngữ pháp',
    searchPlaceholder: 'Tìm thì hoặc cấu trúc...',
    emptyTitle: 'Bạn chưa có cấu trúc ngữ pháp nào',
    emptyDescription: 'Thêm cấu trúc đầu tiên, ví dụ Câu điều kiện hay Câu bị động, để ôn cùng 12 thì.',
    noResults: {
      TENSE: (q: string) => `Không tìm thấy thì nào khớp với "${q}".`,
      CUSTOM: (q: string) => `Không tìm thấy cấu trúc nào khớp với "${q}".`,
    } satisfies Record<GrammarKind, (q: string) => string>,
  },
  detail: {
    title: 'Chi tiết cấu trúc ngữ pháp',
    subtitle: 'Xem đầy đủ phân loại, tiêu đề, công thức, mô tả và ví dụ minh họa',
    back: 'Ngữ pháp tiếng Anh',
    loading: 'Đang tải cấu trúc ngữ pháp…',
    kindLabel: 'Phân loại',
    statusLabel: 'Trạng thái',
    titleLabel: 'Tiêu đề',
    formulaLabel: 'Công thức',
    descriptionLabel: 'Mô tả',
    exampleLabel: 'Ví dụ',
    updateStatus: 'Cập nhật trạng thái:',
    updateStatusGroup: 'Cập nhật trạng thái học',
    backToList: 'Quay lại danh sách',
    edit: 'Sửa',
    editLabel: (title: string) => `Sửa cấu trúc ${title}`,
    delete: 'Xóa',
    deleteLabel: (title: string) => `Xóa cấu trúc ${title}`,
    deleteTitle: 'Xóa cấu trúc ngữ pháp?',
    deleteDescription: (title: string) =>
      `Cấu trúc "${title}" và trạng thái học của nó sẽ bị xóa. Không thể hoàn tác.`,
    deleteConfirm: 'Xóa cấu trúc',
    statusError: 'Chưa lưu được trạng thái học.',
    notFoundTitle: 'Không tìm thấy cấu trúc ngữ pháp',
    notFoundDescription: 'Cấu trúc này không tồn tại hoặc đã bị xóa.',
  },
} as const
