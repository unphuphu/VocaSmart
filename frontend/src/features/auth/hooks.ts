import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

import { fetchCsrf, fetchMe, login, logout, register, type Me } from '@/features/auth/api'

export const authKeys = {
  csrf: ['auth', 'csrf'] as const,
  me: ['me'] as const,
}

export function useCsrf() {
  return useQuery({ queryKey: authKeys.csrf, queryFn: ({ signal }) => fetchCsrf(signal) })
}

export function useMe() {
  return useQuery({ queryKey: authKeys.me, queryFn: ({ signal }) => fetchMe(signal) })
}

/** Đăng nhập/đăng ký xong thì ghi luôn kết quả vào cache `me` để RequireAuth không phải gọi lại. */
function useStoreMe() {
  const queryClient = useQueryClient()
  return (me: Me) => queryClient.setQueryData(authKeys.me, me)
}

export function useLogin() {
  const storeMe = useStoreMe()
  return useMutation({ mutationFn: login, onSuccess: storeMe })
}

export function useRegister() {
  const storeMe = useStoreMe()
  return useMutation({ mutationFn: register, onSuccess: storeMe })
}

/** Đăng xuất xong thì xóa toàn bộ cache để dữ liệu của người trước không còn trên màn hình. */
export function useLogout() {
  const queryClient = useQueryClient()
  return useMutation({ mutationFn: logout, onSettled: () => queryClient.clear() })
}
