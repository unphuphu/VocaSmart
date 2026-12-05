export const layoutMessages = {
  skipToContent: 'Bỏ qua, đến nội dung chính',
  home: 'Voca Smart, về Tổng quan',
  mainNav: 'Điều hướng chính',
  comingSoon: 'Sắp ra mắt',
  dailyGoal: (goal: number) => `Mục tiêu: ${goal} từ/ngày`,
  logout: 'Đăng xuất',
  settings: 'Cài đặt',
  back: (label: string) => `Quay lại ${label}`,
  dashboardTitle: (name: string) => `Chào ${name}`,
  streakLabel: 'Chuỗi ngày học liên tiếp:',
  streakDays: (days: number) => `${days} ngày`,
  streakHint: 'Học hoặc thêm ít nhất một từ mỗi ngày để giữ chuỗi',
} as const
