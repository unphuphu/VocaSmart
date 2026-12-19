import type { ImportIssue, ImportIssueCode, RowStatus } from '@/features/importing/api'

const FIELD: Record<string, string> = {
  term: 'từ',
  meaning: 'nghĩa',
  example: 'câu ví dụ',
  exampleMeaning: 'nghĩa câu ví dụ',
  partOfSpeech: 'từ loại',
  title: 'tiêu đề',
  formula: 'công thức',
  description: 'mô tả',
  details: 'bài học chi tiết',
  name: 'tên chủ đề',
  session: 'số buổi',
  studiedFrom: 'ngày bắt đầu',
  studiedTo: 'ngày kết thúc',
}

const fieldName = (field: string | null) => (field ? (FIELD[field] ?? field) : 'trường này')

/** Câu tiếng Việt cho từng mã kiểm tra của backend (`ImportIssueCode`). */
const ISSUE: Record<ImportIssueCode, (field: string | null) => string> = {
  NOT_JSON: () => 'Không đọc được JSON. Hãy dán nguyên khối JSON mà gia sư AI xuất ra.',
  FORMAT_INVALID: () => 'Trường "format" phải là "vocasmart-import".',
  VERSION_UNSUPPORTED: () => 'Phiên bản file chưa hỗ trợ, chỉ nhận "version": 1.',
  SESSION_REQUIRED: () => 'File thiếu số buổi ("session").',
  SESSION_OUT_OF_RANGE: () => 'Số buổi phải từ 1 đến 365.',
  EMPTY_FILE: () => 'File không có chủ đề từ vựng, cấu trúc ngữ pháp hay thì nào.',
  TOO_MANY_TOPICS: () => 'Một buổi tối đa 4 chủ đề từ vựng.',
  TOO_MANY_WORDS: () => 'Một file tối đa 300 từ.',
  TOO_MANY_GRAMMAR: () => 'Một file tối đa 30 cấu trúc ngữ pháp.',
  LEGACY_FORMAT: () => 'File dạng cũ (category + words): mọi từ được nhập vào một chủ đề. Nên tách từ theo "topics".',
  DATE_INVALID: (field) => `Ngày không đúng dạng YYYY-MM-DD (${fieldName(field)}), đã bỏ qua.`,
  DATE_RANGE_INVALID: () => 'Ngày kết thúc trước ngày bắt đầu, đã bỏ ngày kết thúc.',
  SOURCE_TRUNCATED: () => 'Tên nguồn dài quá 30 ký tự, đã cắt bớt.',
  TENSE_UNKNOWN: (field) => `Không có thì "${field ?? ''}" trong 12 thì, đã bỏ qua.`,
  TOPIC_NAME_REQUIRED: () => 'Chủ đề thiếu tên.',
  TOPIC_NAME_TOO_LONG: () => 'Tên chủ đề dài quá 60 ký tự.',
  TOPIC_DESCRIPTION_TOO_LONG: () => 'Mô tả chủ đề dài quá 200 ký tự, đã bỏ mô tả.',
  REQUIRED: (field) => `Thiếu ${fieldName(field)}.`,
  TOO_LONG: (field) => `${capitalize(fieldName(field))} quá dài.`,
  TOPIC_INVALID: () => 'Chủ đề của từ này không hợp lệ.',
  DUPLICATE_IN_FILE: () => 'Trùng với một dòng phía trên trong file.',
  DUPLICATE_EXISTING: () => 'Đã có trong danh mục hoặc trong ngữ pháp của bạn.',
  DUPLICATE_SYSTEM_TENSE: () => 'Đây là một trong 12 thì có sẵn: không tạo cấu trúc mới, chỉ liên kết buổi học với thì này.',
  MEANING_HAS_PARENTHESES: () => 'Nghĩa có phần trong ngoặc, gõ nghĩa ngắn có thể bị chấm sai.',
  MEANING_PARENTHESES_REMOVED: () => 'Đã bỏ phần trong ngoặc ở nghĩa để chấm gõ nghĩa đúng.',
  PART_OF_SPEECH_UNKNOWN: () => 'Không nhận ra từ loại, đã để trống.',
  TITLE_MISSING_ENGLISH: () => 'Tiêu đề nên theo mẫu "Tên tiếng Việt (English name)".',
  DETAILS_NO_EXAMPLES: () => 'Bài học chưa có câu ví dụ theo ký hiệu "> " và "= ".',
  DETAILS_EXAMPLE_WITHOUT_MEANING: () => 'Có câu ví dụ "> " thiếu dòng nghĩa "= " ngay sau.',
}

function capitalize(text: string) {
  return text.charAt(0).toUpperCase() + text.slice(1)
}

export function issueMessage(issue: ImportIssue): string {
  return ISSUE[issue.code]?.(issue.field) ?? issue.code
}

export const importMessages = {
  title: 'Nhập bài học',
  subtitle: 'Dán JSON gia sư AI xuất sau mỗi buổi học',
  back: 'Bài học',
  source: {
    heading: 'Nội dung buổi học',
    label: 'Dán JSON',
    hint: 'Dán nguyên khối JSON, kể cả dòng ```json ở đầu và cuối. Tối đa 512 KB.',
    placeholder: '{\n  "format": "vocasmart-import",\n  "version": 1,\n  "session": 20,\n  ...\n}',
    chooseFile: 'Chọn file .json',
    fileError: 'Không đọc được file này.',
    check: 'Kiểm tra',
    checking: 'Đang kiểm tra…',
    empty: 'Hãy dán JSON hoặc chọn file trước.',
    clear: 'Xóa nội dung',
  },
  options: {
    heading: 'Tùy chọn',
    strip: 'Bỏ phần trong ngoặc ở nghĩa',
    stripHint: 'Ví dụ "gặp (ai đó lần đầu)" thành "gặp", để gõ nghĩa ngắn vẫn được chấm đúng.',
    update: 'Cập nhật nghĩa của từ đã có',
    updateHint: 'Từ đã có trong danh mục được ghi nghĩa và ví dụ mới. Lịch ôn không đổi.',
  },
  guide: {
    heading: 'Cách nhập mỗi ngày',
    steps: [
      'Cuối buổi, gõ XUẤT trong cuộc trò chuyện với gia sư AI.',
      'Chép toàn bộ khối JSON và dán vào ô bên trái.',
      'Bấm Kiểm tra, xem lại các dòng có cảnh báo rồi bấm Nhập.',
    ],
  },
  preview: {
    heading: 'Xem trước',
    session: (n: number) => `Buổi ${n}`,
    dates: (from: string, to: string | null) => (to && to !== from ? `${from} – ${to}` : from),
    stats: {
      words: 'Từ vựng',
      grammar: 'Ngữ pháp',
      warnings: 'Cảnh báo',
      duplicates: 'Trùng',
      errors: 'Lỗi',
    },
    invalid: 'Không nhập được file này',
    fileNotes: 'Lưu ý về file',
    alreadyImported: (when: string) => `File này đã được nhập lúc ${when}. Nhập lại sẽ không tạo bản sao.`,
    lessonExists: (n: number) => `Đã có Buổi ${n}: nội dung mới sẽ được gộp vào buổi này.`,
    topic: (name: string, count: number) => `${name} · ${count} từ`,
    category: 'Nhập vào danh mục',
    newCategory: (name: string) => `Danh mục mới "${name}"`,
    sameName: (name: string) => `Danh mục "${name}" (đã có)`,
    wordsTable: (name: string) => `Từ vựng chủ đề ${name}`,
    columns: { term: 'Từ', meaning: 'Nghĩa', example: 'Ví dụ', status: 'Trạng thái' },
    grammarHeading: 'Ngữ pháp',
    tensesHeading: 'Thì sẽ liên kết',
    noGrammar: 'Buổi này không có cấu trúc ngữ pháp mới.',
    showDetails: 'Xem bài học chi tiết',
    linkedTense: (name: string) => `Liên kết thì ${name}`,
    newCategories: (n: number) => (n > 0 ? `tạo ${n} danh mục mới` : 'không tạo danh mục mới'),
  },
  status: {
    NEW: 'Mới',
    WARNING: 'Cảnh báo',
    DUPLICATE: 'Trùng',
    ERROR: 'Lỗi',
  } satisfies Record<RowStatus, string>,
  submit: (n: number) => `Nhập ${n} mục`,
  submitting: 'Đang nhập…',
  nothingToImport: 'Không có mục nào để nhập.',
  cancel: 'Làm lại',
  done: (words: number, grammar: number, skipped: number, exercises = 0) =>
    `Đã nhập ${words} từ, ${grammar} cấu trúc${exercises > 0 ? `, ${exercises} bài tập` : ''}${skipped > 0 ? `, bỏ qua ${skipped}` : ''}.`,
  history: {
    heading: 'Lịch sử nhập',
    empty: 'Chưa có lần nhập nào.',
    item: (session: number | null) => (session === null ? 'Buổi đã xóa' : `Buổi ${session}`),
    counts: (words: number, updated: number, grammar: number) =>
      [`${words} từ mới`, updated > 0 ? `${updated} từ cập nhật` : null, `${grammar} cấu trúc`]
        .filter(Boolean)
        .join(' · '),
    undo: 'Hoàn tác',
    undoLabel: (session: number | null, when: string) =>
      `Hoàn tác lần nhập ${session === null ? '' : `Buổi ${session} `}lúc ${when}`,
    confirmTitle: 'Hoàn tác lần nhập này?',
    confirmDescription: (words: number, grammar: number) =>
      `Sẽ xóa ${words} từ và ${grammar} cấu trúc do lần nhập này tạo, kể cả lịch ôn của chúng. Từ chỉ được cập nhật nghĩa sẽ giữ nghĩa mới. Buổi học không còn nội dung sẽ bị xóa theo.`,
    confirm: 'Hoàn tác',
    undone: (words: number, grammar: number) => `Đã hoàn tác: xóa ${words} từ, ${grammar} cấu trúc.`,
  },
} as const
