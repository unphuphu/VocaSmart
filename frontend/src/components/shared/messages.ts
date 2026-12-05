/** Chữ của component dùng chung. */
export const sharedMessages = {
  retry: 'Thử lại',
  cancel: 'Hủy',
  loading: 'Đang tải…',
  comingSoon: 'Sắp ra mắt',
  comingSoonDescription: 'Tính năng này sẽ có trong bản cập nhật tới.',
  serverWaking: 'Đang kết nối máy chủ…',
  serverWakingHint: 'Máy chủ đang khởi động, lần đầu có thể mất khoảng 1 phút.',
  speak: (text: string) => `Nghe phát âm từ ${text}`,
  previousPage: 'Trước',
  nextPage: 'Sau',
  pageNumber: (page: number) => `Trang ${page}`,
  closeToast: 'Đóng thông báo',
  calendar: {
    month: (year: number, month: number) => `Tháng ${month}, ${year}`,
    previous: 'Tháng trước',
    next: 'Tháng sau',
    weekdays: ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN'],
    weekdayNames: ['Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy', 'Chủ nhật'],
    day: (day: number, month: number, year: number, { studied, today }: { studied: boolean; today: boolean }) =>
      [`${day} tháng ${month}, ${year}`, today ? 'hôm nay' : null, studied ? 'đã học' : 'chưa học']
        .filter(Boolean)
        .join(', '),
    legend: 'Ngày đã vào học',
    studied: (studied: number, total: number) => `${studied} / ${total} ngày`,
    keyboardHint: 'Dùng phím mũi tên để đi qua các ngày, Page Up / Page Down để chuyển tháng.',
  },
} as const
