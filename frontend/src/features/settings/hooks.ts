import { useMutation, useQueryClient } from '@tanstack/react-query'

import type { Me } from '@/features/auth/api'
import { authKeys } from '@/features/auth/hooks'
import { changePassword, deleteAccount, updateSettings } from '@/features/settings/api'

/** Lưu xong thì ghi hồ sơ mới vào cache `me` để Sidebar, lời chào, giao diện cập nhật ngay. */
export function useUpdateSettings() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: updateSettings,
    onSuccess: (me: Me) => queryClient.setQueryData(authKeys.me, me),
  })
}

export function useChangePassword() {
  return useMutation({ mutationFn: changePassword })
}

/** Xóa tài khoản xong thì xóa toàn bộ cache, như đăng xuất. */
export function useDeleteAccount() {
  const queryClient = useQueryClient()
  return useMutation({ mutationFn: deleteAccount, onSuccess: () => queryClient.clear() })
}
