import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

import {
  checkPractice,
  createPractice,
  deleteLesson,
  fetchLesson,
  fetchLessons,
  updateLessonStatus,
  type LessonDetail,
  type LessonStatus,
  type PracticeCheckRequest,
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

/** Tạo bộ câu luyện tập mới (mỗi lần một `seed` mới). Không làm mới dữ liệu khác vì luyện tập không đổi lịch ôn. */
export function useCreatePractice(session: number) {
  return useMutation({ mutationFn: (count: number) => createPractice(session, count) })
}

export function useCheckPractice(session: number) {
  return useMutation({ mutationFn: (body: PracticeCheckRequest) => checkPractice(session, body) })
}
