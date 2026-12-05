/** Chữ của màn Tổng quan (theo dashboard.html; sửa theo PRD 4.2 và 3.2 khi Stitch khác). */

export type DashboardMode = 'flashcard' | 'daily' | 'weekly' | 'random' | 'category'

const WEEKDAYS = ['Chủ nhật', 'Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy']

export const dashboardMessages = {
  greeting: (name: string, due: number) => `Chào ${name}, hôm nay có ${due} từ cần ôn`,
  /** `today` dạng `YYYY-MM-DD` (ngày theo múi giờ người dùng, backend trả) ⇒ "Thứ Bảy, 05/12". */
  date: (today: string) => {
    const [year, month, day] = today.split('-').map(Number) as [number, number, number]
    const weekday = WEEKDAYS[new Date(Date.UTC(year, month - 1, day)).getUTCDay()]
    return `${weekday}, ${String(day).padStart(2, '0')}/${String(month).padStart(2, '0')}`
  },
  subtitle: (date: string) => `${date} • Duy trì nhịp học đều đặn mỗi ngày`,
  loading: 'Đang tải Tổng quan…',

  review: {
    title: 'Kiểm tra từ mới',
    subtitle: 'Chọn hình thức ôn tập phù hợp với thời gian của bạn',
    progress: (reviewed: number, goal: number) => `${reviewed} / ${goal}`,
    progressUnit: 'từ hôm nay',
    progressLabel: (reviewed: number, goal: number) => `Đã ôn ${reviewed} trên ${goal} từ hôm nay`,
    modeLabel: 'Chế độ kiểm tra từ mới',
    modes: {
      flashcard: 'Flashcard',
      daily: 'Theo ngày',
      weekly: 'Theo tuần',
      random: 'Ngẫu nhiên',
      category: 'Theo danh mục',
    } satisfies Record<DashboardMode, string>,
    start: {
      flashcard: 'Bắt đầu ôn Flashcard',
      daily: 'Kiểm tra từ theo ngày',
      weekly: 'Kiểm tra từ theo tuần',
      random: 'Kiểm tra từ ngẫu nhiên',
      category: 'Kiểm tra theo danh mục',
    } satisfies Record<DashboardMode, string>,
    summary: {
      flashcard: (due: number) => `${due} thẻ cần ôn tập`,
      daily: () => 'Gõ nghĩa các từ học hôm nay',
      weekly: () => 'Từ thêm hoặc làm sai trong 7 ngày qua',
      random: () => 'Từ chọn ngẫu nhiên trong toàn bộ kho',
      category: (_due: number, categories: number) => `Chọn một trong ${categories} danh mục của bạn`,
    } satisfies Record<DashboardMode, (due: number, categories: number) => string>,
    test: 'Làm bài kiểm tra',
    flip: 'Lật xem nghĩa tiếng Việt',
    unflip: 'Xem lại từ tiếng Anh',
    noDueTitle: 'Bạn đã ôn hết từ đến hạn hôm nay',
    noDueDescription: 'Từ tiếp theo sẽ đến hạn trong những ngày tới. Bạn vẫn có thể làm bài kiểm tra.',
    newUserTitle: 'Bạn chưa có từ nào, hãy tạo danh mục đầu tiên',
    newUserDescription: 'Tạo danh mục theo chủ đề rồi thêm từ để bắt đầu ôn tập.',
    noWordsTitle: 'Bạn chưa có từ nào, hãy thêm từ đầu tiên',
    noWordsDescription: 'Từ mới đến hạn ôn ngay trong ngày bạn thêm.',
    addWord: 'Thêm từ mới',
  },

  skills: {
    title: 'Luyện tập kỹ năng',
    comingSoon: 'Sắp ra mắt',
    open: 'Bắt đầu luyện tập',
    grammar: {
      title: 'Ngữ pháp tiếng Anh',
      description: (tenses: number, structures: number) => `${tenses} thì cơ bản & ${structures} cấu trúc của bạn`,
      current: (title: string) => `Đang học: ${title}`,
      allLearned: 'Đã học xong các thì',
      learned: (learned: number, total: number) => `${learned}/${total} thì`,
    },
    translation: { title: 'Dịch tiếng Anh', description: 'Dịch song ngữ Anh – Việt, lưu từ vựng nổi bật vào danh mục' },
    shadowing: { title: 'Luyện Shadowing', description: 'Nghe và nhại theo ngữ điệu chuẩn từng câu' },
    chat: { title: 'Chat AI', description: 'Trò chuyện tiếng Anh theo chủ đề, AI đóng vai và gợi ý câu trả lời' },
  },

  categories: {
    title: 'Danh mục từ mới',
    manage: 'Quản lý',
    due: (count: number) => `${count} từ cần ôn hôm nay`,
    words: (count: number) => `${count} từ`,
    empty: 'Bạn chưa có danh mục nào.',
    create: 'Tạo danh mục mới',
  },

  calendar: {
    title: 'Lịch học tập',
  },
} as const
