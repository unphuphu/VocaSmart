/** Chữ của ô tìm kiếm toàn cục (PRD 4.9, kiến trúc mục 5.6). */
export const searchMessages = {
  label: 'Tìm từ vựng, thì hoặc cấu trúc',
  placeholder: 'Tìm từ vựng, thì hoặc cấu trúc...',
  listLabel: 'Gợi ý tìm kiếm',
  loading: 'Đang tìm gợi ý…',
  empty: 'Không tìm thấy từ vựng hay ngữ pháp phù hợp',
  error: 'Không tải được gợi ý, vui lòng thử lại.',
  type: {
    WORD: 'Từ vựng',
    TENSE: 'Thì tiếng Anh',
    STRUCTURE: 'Cấu trúc ngữ pháp',
  },
  optionLabel: (title: string, subtitle: string) => `${title} - ${subtitle}`,
} as const
