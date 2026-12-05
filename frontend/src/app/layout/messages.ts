export const layoutMessages = {
  home: 'Voca Smart, về Tổng quan',
  mainNav: 'Điều hướng chính',
  comingSoon: 'Sắp ra mắt',
  dailyGoal: (goal: number) => `Mục tiêu: ${goal} từ/ngày`,
  logout: 'Đăng xuất',
  back: (label: string) => `Quay lại ${label}`,
  dashboardTitle: (name: string) => `Chào ${name}`,
} as const
