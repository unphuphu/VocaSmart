import { useMutation, useQueryClient } from '@tanstack/react-query'

import { dashboardKeys } from '@/features/dashboard/hooks'
import { translateText, type TranslationRequest } from '@/features/translation/api'

/**
 * `POST /translations` không đổi dữ liệu học nên chỉ đánh dấu cũ thẻ Tổng quan (số lượt còn lại), không tải lại ngay.
 * `remainingToday` nằm trong kết quả của mutation, màn hình đọc từ `mutation.data`.
 */
export function useTranslate() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: TranslationRequest) => translateText(body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: dashboardKeys.all, refetchType: 'none' }),
  })
}
