import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

import { authKeys } from '@/features/auth/hooks'
import { dashboardKeys } from '@/features/dashboard/hooks'
import {
  fetchShadowingLesson,
  fetchShadowingLessons,
  submitShadowingAttempt,
  type ShadowingAttemptRequest,
} from '@/features/shadowing/api'

export const shadowingKeys = {
  all: ['shadowing'] as const,
  lessons: ['shadowing', 'lessons'] as const,
  lesson: (id: string) => ['shadowing', 'lesson', id] as const,
}

export function useShadowingLessons() {
  return useQuery({ queryKey: shadowingKeys.lessons, queryFn: ({ signal }) => fetchShadowingLessons(signal) })
}

export function useShadowingLesson(id: string | undefined) {
  return useQuery({
    queryKey: shadowingKeys.lesson(id ?? ''),
    queryFn: ({ signal }) => fetchShadowingLesson(id!, signal),
    enabled: id !== undefined,
  })
}

/**
 * *Hoàn thành bài*: backend lưu lượt luyện và ghi hôm nay là ngày học (Q54). Làm mới `me` (streak trên Topbar),
 * danh sách và chi tiết bài (lượt gần nhất); Tổng quan (lịch học) chỉ đánh dấu cũ.
 */
export function useSubmitShadowingAttempt(lessonId: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: ShadowingAttemptRequest) => submitShadowingAttempt(lessonId, body),
    onSuccess: () =>
      Promise.all([
        queryClient.invalidateQueries({ queryKey: authKeys.me }),
        queryClient.invalidateQueries({ queryKey: shadowingKeys.all }),
        queryClient.invalidateQueries({ queryKey: dashboardKeys.all, refetchType: 'none' }),
      ]),
  })
}
