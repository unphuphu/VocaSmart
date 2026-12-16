import type { FlashcardRating, ReviewMode, ReviewScope } from '@/features/review/api'

/** Chữ của màn Kiểm tra, Flashcard và Tổng hợp (theo review-*.html; sửa chính tả theo PRD 4.4). */
export const reviewMessages = {
  title: 'Kiểm tra từ mới & Flashcard',
  subtitle: 'Ôn tập chủ động theo ngày, tuần, ngẫu nhiên hoặc theo danh mục',
  modeLabel: 'Chế độ kiểm tra từ mới',
  modes: {
    FLASHCARD: 'Flashcard',
    DAILY: 'Theo ngày',
    WEEKLY: 'Theo tuần',
    RANDOM: 'Từ mới ngẫu nhiên',
    CATEGORY: 'Theo danh mục',
  } satisfies Record<ReviewMode, string>,
  stageTitles: {
    FLASHCARD: 'Phiên Flashcard hôm nay',
    DAILY: 'Kiểm tra từ mới theo ngày',
    WEEKLY: 'Kiểm tra từ mới theo tuần',
    RANDOM: 'Kiểm tra từ mới ngẫu nhiên',
    CATEGORY: 'Kiểm tra từ mới theo danh mục',
  } satisfies Record<ReviewMode, string>,
  scope: {
    label: 'Phạm vi:',
    loading: 'Đang tải phạm vi…',
    words: (count: number) => `${count} từ`,
    option: (name: string, count: number) => `${name} (${count} từ)`,
    groups: {
      LEARNED_TODAY: 'Từ học hôm nay',
      DUE_TODAY: 'Đến hạn ôn hôm nay',
      ALL: 'Toàn bộ kho',
      CATEGORY: 'Danh mục',
      LESSON: 'Buổi học',
    } satisfies Record<ReviewScope, string>,
    learnedToday: 'Từ học hôm nay',
    allCategories: 'Tất cả danh mục',
    weekly: 'Thêm hoặc làm sai trong 7 ngày qua',
    random: 'Ngẫu nhiên trong toàn bộ kho',
  },
  start: {
    heading: 'Sẵn sàng kiểm tra',
    description: (count: number) =>
      count === 0
        ? 'Phạm vi này chưa có từ nào. Hãy chọn phạm vi khác hoặc thêm từ mới.'
        : `Phiên này có ${count} từ. Gõ nghĩa tiếng Việt của từng từ rồi nhấn Kiểm tra.`,
    flashcardDescription: (count: number) =>
      count === 0
        ? 'Phạm vi này chưa có từ nào. Hãy chọn phạm vi khác hoặc thêm từ mới.'
        : `Phiên này có ${count} thẻ. Lật thẻ để xem nghĩa rồi tự chấm mức độ nhớ.`,
    button: 'Bắt đầu',
    starting: 'Đang tạo phiên…',
    categoryHeading: 'Chọn danh mục muốn kiểm tra',
    categoryDescription: 'Chọn một chủ đề từ vựng bên dưới rồi nhấn Đồng ý để bắt đầu làm bài kiểm tra',
    categorySelect: 'Chọn danh mục từ mới',
    confirm: 'Đồng ý',
    noCategories: 'Bạn chưa có danh mục nào.',
  },
  progress: (position: number, total: number) => `${position} / ${total}`,
  notStarted: 'Chưa bắt đầu',
  typing: {
    hint: 'Gợi ý',
    hideHint: 'Ẩn gợi ý',
    noHint: 'Từ này chưa có câu ví dụ',
    example: (example: string) => `Ví dụ: "${example}"`,
    answerLabel: 'Điền nghĩa tiếng Việt',
    answerPlaceholder: 'Nhập nghĩa tiếng Việt của từ trên...',
    check: 'Kiểm tra',
    dontKnow: 'Không biết',
    checking: 'Đang chấm…',
    next: 'Từ tiếp theo',
    correct: 'Chính xác',
    wrong: (meaning: string) => `Sai rồi! Nghĩa của từ là: ${meaning}`,
    countdown: (seconds: number) => `Chuyển sau ${seconds}s`,
  },
  stats: {
    heading: 'Kết quả phiên học',
    percent: (percent: number) => `${percent}% đúng`,
    mastered: 'Đã thuộc',
    needsReview: 'Cần ôn',
    notRemembered: 'Chưa nhớ',
  },
  upNext: {
    heading: 'Từ tiếp theo',
    remaining: (count: number) => `Còn ${count} từ`,
    none: 'Đây là từ cuối cùng.',
  },
  empty: {
    title: 'Không có từ nào trong phạm vi này',
    description: 'Thêm từ mới vào kho hoặc chọn một phạm vi khác để bắt đầu kiểm tra.',
    addWord: 'Thêm từ mới',
    otherScope: 'Chọn phạm vi khác',
  },
  loading: 'Đang tải phiên kiểm tra…',
  flashcard: {
    frontHint: 'Nhấn "Lật thẻ" để kiểm tra nghĩa tiếng Việt',
    flip: 'Lật thẻ xem nghĩa',
    flipBack: 'Xem lại mặt trước',
    rateLabel: 'Tự chấm mức độ nhớ',
    ratings: {
      NOT_REMEMBERED: 'Chưa nhớ',
      NEED_REVIEW: 'Cần ôn thêm',
      MASTERED: 'Đã thuộc',
    } satisfies Record<FlashcardRating, string>,
  },
  summary: {
    title: 'Tổng hợp kết quả kiểm tra',
    subtitle: (mode: string, answered: number, total: number) => `Chế độ: ${mode} • Hoàn thành ${answered} / ${total} từ`,
    back: 'Kiểm tra từ mới',
    tableHeading: 'Danh sách từ đã kiểm tra',
    tableDescription: 'Đối chiếu nghĩa của từ và phần nghĩa bạn đã điền',
    count: (answered: number, total: number) => `${answered} / ${total} từ`,
    columns: { term: 'Từ đã kiểm tra', meaning: 'Nghĩa của từ', answer: 'Nghĩa đã điền', status: 'Trạng thái' },
    flashcardAnswer: 'Mức tự chấm',
    emptyAnswer: '(bỏ trống)',
    notAnswered: 'Chưa làm',
    hidden: '—',
    correct: 'Đúng',
    wrong: 'Sai',
    retry: (count: number) => `Ôn lại ${count} từ sai`,
    retrying: 'Đang tạo phiên…',
    newRound: 'Bắt đầu lượt mới',
    statsHeading: 'Thông số kết quả',
    leitnerNote: 'Mức “Đã thuộc” chỉ đưa từ lên một hộp ôn tập. Từ được tính là Đã thuộc trong danh mục khi lên tới hộp 3.',
    noWords: 'Phiên này không còn từ nào.',
    encouragement: (answered: number, correct: number, wrong: number) => {
      if (answered === 0) return 'Bạn chưa trả lời từ nào trong phiên này. Hãy bắt đầu một lượt mới nhé.'
      if (wrong === 0) return `Tuyệt vời! Bạn đã trả lời đúng cả ${correct} từ. Hãy giữ nhịp ôn tập mỗi ngày.`
      if (correct === 0) return `Đừng nản lòng! Hãy ôn lại ${wrong} từ còn nhầm lẫn, lần sau sẽ tốt hơn.`
      return `Bạn đã nắm chắc ${correct} từ. Hãy ôn lại ${wrong} từ còn nhầm lẫn để ghi nhớ lâu hơn.`
    },
    loading: 'Đang tải kết quả…',
  },
}
