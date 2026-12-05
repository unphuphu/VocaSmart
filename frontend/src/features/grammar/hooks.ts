import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

import {
  createGrammarTopic,
  deleteGrammarTopic,
  fetchGrammarList,
  fetchGrammarTopic,
  updateGrammarProgress,
  updateGrammarTopic,
  type GrammarKind,
  type GrammarRequest,
  type GrammarStatus,
  type GrammarTopic,
} from '@/features/grammar/api'

export const grammarKeys = {
  all: ['grammar'] as const,
  lists: ['grammar', 'list'] as const,
  list: (kind: GrammarKind) => ['grammar', 'list', kind] as const,
  detail: (id: string) => ['grammar', 'detail', id] as const,
}

/** Thẻ của một tab. `enabled: false` để chỉ đọc cache (ví dụ lấy `counts` của tab kia khi đang tải tab mới). */
export function useGrammarList(kind: GrammarKind, { enabled = true }: { enabled?: boolean } = {}) {
  return useQuery({
    queryKey: grammarKeys.list(kind),
    queryFn: ({ signal }) => fetchGrammarList(kind, signal),
    enabled,
  })
}

export function useGrammarTopic(id: string) {
  return useQuery({
    queryKey: grammarKeys.detail(id),
    queryFn: ({ signal }) => fetchGrammarTopic(id, signal),
  })
}

/**
 * Đổi trạng thái học: cập nhật lạc quan ở Chi tiết, lỗi thì trả lại trạng thái cũ. Xong thì làm mới danh sách
 * (huy hiệu trên thẻ) và Tổng quan (đếm số thì đã học).
 */
export function useUpdateGrammarProgress(id: string) {
  const queryClient = useQueryClient()
  const key = grammarKeys.detail(id)
  const mutationKey = ['grammar', 'progress', id]
  return useMutation({
    mutationKey,
    mutationFn: (status: GrammarStatus) => updateGrammarProgress(id, status),
    onMutate: async (status) => {
      await queryClient.cancelQueries({ queryKey: key })
      const previous = queryClient.getQueryData<GrammarTopic>(key)
      if (previous) {
        queryClient.setQueryData<GrammarTopic>(key, { ...previous, status })
      }
      return { previous }
    },
    onError: (_error, _status, context) => {
      if (context?.previous) {
        queryClient.setQueryData(key, context.previous)
      }
    },
    onSuccess: (topic) => {
      // Bấm liên tiếp: chỉ lấy kết quả của lần bấm cuối, tránh response cũ ghi đè lựa chọn mới.
      if (queryClient.isMutating({ mutationKey }) === 1) {
        queryClient.setQueryData(key, topic)
      }
    },
    onSettled: () =>
      Promise.all(
        [grammarKeys.lists, ['dashboard']].map((queryKey) => queryClient.invalidateQueries({ queryKey })),
      ),
  })
}

/**
 * Thêm (không có `id`) hoặc sửa cấu trúc cá nhân. Xong thì ghi Chi tiết vào cache và làm mới danh sách, Tổng quan,
 * để khi về `/grammar?tab=structures` thẻ mới hiện ngay.
 */
export function useSaveGrammarTopic(id?: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: GrammarRequest) => (id ? updateGrammarTopic(id, body) : createGrammarTopic(body)),
    onSuccess: (topic) => {
      queryClient.setQueryData(grammarKeys.detail(topic.id), topic)
      return Promise.all(
        [grammarKeys.lists, ['dashboard']].map((queryKey) => queryClient.invalidateQueries({ queryKey })),
      )
    },
  })
}

/** Xóa cấu trúc cá nhân. Cache Chi tiết do trang tự bỏ sau khi đã rời trang. */
export function useDeleteGrammarTopic() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: deleteGrammarTopic,
    onSuccess: () =>
      Promise.all(
        [grammarKeys.lists, ['dashboard']].map((queryKey) => queryClient.invalidateQueries({ queryKey })),
      ),
  })
}
