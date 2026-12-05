/** Chữ của component dùng chung. */
export const sharedMessages = {
  retry: 'Thử lại',
  cancel: 'Hủy',
  loading: 'Đang tải…',
  comingSoon: 'Sắp ra mắt',
  comingSoonDescription: 'Tính năng này sẽ có trong bản cập nhật tới.',
  underConstruction: 'Màn hình này đang được xây dựng.',
  serverWaking: 'Đang kết nối máy chủ…',
  serverWakingHint: 'Máy chủ đang khởi động, lần đầu có thể mất khoảng 1 phút.',
  speak: (text: string) => `Nghe phát âm từ ${text}`,
  previousPage: 'Trước',
  nextPage: 'Sau',
  pageNumber: (page: number) => `Trang ${page}`,
  closeToast: 'Đóng thông báo',
} as const
