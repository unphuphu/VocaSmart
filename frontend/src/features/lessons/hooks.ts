import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

import { dashboardKeys } from '@/features/dashboard/hooks'
import {
  checkPractice,
  createPractice,
  deleteLesson,
  fetchLesson,
  fetchLessons,
  finishPractice,
  updateLessonStatus,
  type LessonDetail,
  type LessonStatus,
  type PracticeCheckRequest,
  type PracticeFinishRequest,
} from '@/features/lessons/api'

export const lessonKeys = {
  all: ['lessons'] as const,
  list: (status: LessonStatus | null) => ['lessons', 'list', status ?? 'ALL'] as const,
  detail: (session: number) => ['lessons', 'detail', session] as const,
}

export function useLessons(status: LessonStatus | null = null) {
  return useQuery({ queryKey: lessonKeys.list(status), queryFn: ({ signal }) => fetchLessons(status, signal) })
}

export function useLesson(session: number) {
  return useQuery({
    queryKey: lessonKeys.detail(session),
    queryFn: ({ signal }) => fetchLesson(session, signal),
    enabled: Number.isInteger(session) && session > 0,
  })
}

/** Đổi trạng thái buổi: cập nhật lạc quan ở chi tiết, lỗi thì trả lại; xong thì làm mới danh sách và lộ trình. */
export function useUpdateLessonStatus(session: number) {
  const queryClient = useQueryClient()
  const key = lessonKeys.detail(session)
  return useMutation({
    mutationFn: (status: LessonStatus) => updateLessonStatus(session, status),
    onMutate: async (status) => {
      await queryClient.cancelQueries({ queryKey: key })
      const previous = queryClient.getQueryData<LessonDetail>(key)
      if (previous) {
        queryClient.setQueryData<LessonDetail>(key, { ...previous, lesson: { ...previous.lesson, status } })
      }
      return { previous }
    },
    onError: (_error, _status, context) => {
      if (context?.previous) queryClient.setQueryData(key, context.previous)
    },
    onSettled: () => queryClient.invalidateQueries({ queryKey: lessonKeys.all }),
  })
}

export function useDeleteLesson() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: deleteLesson,
    onSuccess: () => queryClient.invalidateQueries(),
  })
}

/**
 * Tạo bộ câu luyện tập mới (mỗi lần một `seed` mới). Buổi Chưa học thành Đang học (Q63) nên làm mới danh sách buổi;
 * lịch ôn không đổi.
 */
export function useCreatePractice(session: number) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (count: number) => createPractice(session, count),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: lessonKeys.all }),
  })
}

/** Nộp bộ câu đã làm xong (Q63): lưu điểm, có thể chuyển buổi sang Đã học; làm mới buổi học và Tổng quan. */
export function useFinishPractice(session: number) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: PracticeFinishRequest) => finishPractice(session, body),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: lessonKeys.all })
      void queryClient.invalidateQueries({ queryKey: dashboardKeys.all })
    },
  })
}

export function useCheckPractice(session: number) {
  return useMutation({ mutationFn: (body: PracticeCheckRequest) => checkPractice(session, body) })
}
