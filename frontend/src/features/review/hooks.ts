import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

import { authKeys } from '@/features/auth/hooks'
import {
  createSession,
  fetchActiveSession,
  fetchScopes,
  fetchSummary,
  retryWrong,
  submitAnswer,
  type AnswerRequest,
  type ReviewMode,
} from '@/features/review/api'

export const reviewKeys = {
  all: ['review'] as const,
  scopes: (mode: ReviewMode) => ['review', 'scopes', mode] as const,
  active: ['review', 'active'] as const,
  summary: (id: string) => ['review', 'summary', id] as const,
}

/**
 * Trả lời câu ôn đổi hộp, lịch ôn và tiến độ ngày: làm mới các màn khác hiển thị những số này. Các màn đó chỉ bị
 * đánh dấu cũ (không gọi lại ngay, để phiên đang làm không bị nạp lại). Riêng `me` gọi lại ngay vì `StreakBadge`
 * trên Topbar đang hiển thị streak; không chờ lời gọi này để phản hồi chấm bài không bị chậm thêm một lượt mạng.
 */
function useInvalidateLearningData() {
  const queryClient = useQueryClient()
  return () => {
    void queryClient.invalidateQueries({ queryKey: authKeys.me })
    return Promise.all(
      [reviewKeys.all, ['words'], ['categories'], ['dashboard']].map((queryKey) =>
        queryClient.invalidateQueries({ queryKey, refetchType: 'none' }),
      ),
    )
  }
}

export function useScopes(mode: ReviewMode) {
  return useQuery({ queryKey: reviewKeys.scopes(mode), queryFn: ({ signal }) => fetchScopes(mode, signal) })
}

/**
 * Phiên đang làm, đọc một lần khi mở trang để tiếp tục (PRD AC 6). Không giữ cache sau khi rời trang (`gcTime: 0`)
 * để lần mở sau luôn đọc phiên mới nhất thay vì dựng màn hình từ dữ liệu cũ.
 */
export function useActiveSession() {
  return useQuery({
    queryKey: reviewKeys.active,
    queryFn: ({ signal }) => fetchActiveSession(signal),
    staleTime: 0,
    gcTime: 0,
    refetchOnWindowFocus: false,
  })
}

export function useCreateSession() {
  const invalidate = useInvalidateLearningData()
  return useMutation({ mutationFn: createSession, onSuccess: invalidate })
}

export function useSubmitAnswer(sessionId: string) {
  const invalidate = useInvalidateLearningData()
  return useMutation({
    mutationFn: (body: AnswerRequest) => submitAnswer(sessionId, body),
    onSuccess: invalidate,
  })
}

export function useSummary(id: string) {
  return useQuery({ queryKey: reviewKeys.summary(id), queryFn: ({ signal }) => fetchSummary(id, signal) })
}

export function useRetryWrong() {
  const invalidate = useInvalidateLearningData()
  return useMutation({ mutationFn: retryWrong, onSuccess: invalidate })
}
