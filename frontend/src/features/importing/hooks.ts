import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

import { commitImport, fetchImportHistory, previewImport, undoImport } from '@/features/importing/api'

export const importKeys = {
  history: ['imports', 'history'] as const,
}

export function usePreviewImport() {
  return useMutation({ mutationFn: previewImport })
}

export function useImportHistory() {
  return useQuery({ queryKey: importKeys.history, queryFn: ({ signal }) => fetchImportHistory(signal) })
}

/** Nhập và hoàn tác đổi nhiều nơi (danh mục, từ, ngữ pháp, buổi học, Tổng quan): làm mới mọi query. */
function useInvalidateAll() {
  const queryClient = useQueryClient()
  return () => queryClient.invalidateQueries()
}

export function useCommitImport() {
  const invalidate = useInvalidateAll()
  return useMutation({ mutationFn: commitImport, onSuccess: () => invalidate() })
}

export function useUndoImport() {
  const invalidate = useInvalidateAll()
  return useMutation({ mutationFn: undoImport, onSuccess: () => invalidate() })
}
