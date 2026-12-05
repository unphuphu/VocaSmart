import { keepPreviousData, useQuery } from '@tanstack/react-query'

import { fetchCalendar, fetchDashboard } from '@/features/dashboard/api'

/**
 * Mọi khóa bắt đầu bằng `['dashboard']`: các màn thay đổi từ, danh mục, phiên ôn và ngữ pháp làm mới cả nhóm này
 * (API_DESCRIPTION mục 6.1).
 */
export const dashboardKeys = {
  all: ['dashboard'] as const,
  summary: ['dashboard', 'summary'] as const,
  calendar: (month: string | null) => ['dashboard', 'calendar', month ?? 'current'] as const,
}

export function useDashboard() {
  return useQuery({ queryKey: dashboardKeys.summary, queryFn: ({ signal }) => fetchDashboard(signal) })
}

/** Lịch một tháng; giữ tháng cũ trên màn hình trong lúc tải tháng mới để lịch không nhấp nháy. */
export function useStudyCalendar(month: string | null) {
  return useQuery({
    queryKey: dashboardKeys.calendar(month),
    queryFn: ({ signal }) => fetchCalendar(month, signal),
    placeholderData: keepPreviousData,
  })
}
